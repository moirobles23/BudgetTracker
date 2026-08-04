package com.example.budgettracker;

import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;

public class HomeFragment extends Fragment {

    private BudgetAnalyzer engine;

    private TextView tvSafeToSpend, tvWarningText, tvSimulateResult;
    private TextView tvCurrentBalance, tvDailySpent, tvGoalsHeader;
    private EditText etSimulateItem;
    private RecyclerView rvRecentTransactions, rvHomeGoals;
    private LinearLayout layoutGoalsSection;

    private ArrayList<Expense> recentPreviewList;
    private TransactionAdapter adapter;
    
    private ArrayList<SavingsGoal> goalList;
    private GoalCardAdapter goalAdapter;

    private FirebaseFirestore db;
    private CollectionReference transactionsRef, goalsRef;
    private DocumentReference balanceRef;
    private ListenerRegistration syncListener, goalListener, balanceListener;

    // LOCAL STATE FOR ENGINE SYNC
    private double lastKnownBalance = 0;
    private double lastKnownRemainingDebt = 0;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);

        engine = new BudgetAnalyzer();
        initializeViews(view);

        recentPreviewList = new ArrayList<>();
        adapter = new TransactionAdapter(recentPreviewList);
        rvRecentTransactions.setLayoutManager(new LinearLayoutManager(getContext()));
        rvRecentTransactions.setAdapter(adapter);

        goalList = new ArrayList<>();
        goalAdapter = new GoalCardAdapter(goalList);
        rvHomeGoals.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        rvHomeGoals.setAdapter(goalAdapter);

        db = FirebaseFirestore.getInstance();
        String userId = FirebaseAuth.getInstance().getUid();
        if (userId != null) {
            transactionsRef = db.collection("users").document(userId).collection("transactions");
            goalsRef = db.collection("users").document(userId).collection("savings_goals");
            balanceRef = db.collection("users").document(userId);
        }

        setupAffordabilityEngine();

        if (transactionsRef != null) {
            setupRealTimeSync();
            setupGoalSync();
            setupBalanceSync();
        }

        return view;
    }

    private void initializeViews(View view) {
        tvSafeToSpend = view.findViewById(R.id.tvSafeToSpend);
        tvWarningText = view.findViewById(R.id.tvWarningText);
        tvSimulateResult = view.findViewById(R.id.tvSimulateResult);
        tvCurrentBalance = view.findViewById(R.id.tvCurrentBalance);
        tvDailySpent = view.findViewById(R.id.tvDailySpent);
        tvGoalsHeader = view.findViewById(R.id.tvGoalsHeader); 
        layoutGoalsSection = view.findViewById(R.id.layoutGoalsSection); 
        
        etSimulateItem = view.findViewById(R.id.etSimulateItem);
        rvRecentTransactions = view.findViewById(R.id.rvRecentTransactions);
        rvHomeGoals = view.findViewById(R.id.rvHomeGoals);

        // Hide simulate button from old UI
        View btnSim = view.findViewById(R.id.btnSimulate);
        if (btnSim != null) btnSim.setVisibility(View.GONE);
    }

    private void setupAffordabilityEngine() {
        etSimulateItem.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (s == null || s.toString().trim().isEmpty()) {
                    tvSimulateResult.setText("Result: --");
                    tvSimulateResult.setTextColor(Color.parseColor("#757575"));
                    return;
                }
                
                try {
                    String input = s.toString().trim();
                    if (input.equals(".")) {
                        tvSimulateResult.setText("Result: --");
                        return;
                    }
                    double cost = Double.parseDouble(input);
                    if (cost <= 0) {
                        tvSimulateResult.setText("Enter valid amount.");
                        return;
                    }

                    // ENGINE RE-SYNCED: Uses the same logic as the Hero Card
                    String result = engine.simulatePurchase(cost);
                    tvSimulateResult.setText(result);

                    if(result.startsWith("OKAY")) tvSimulateResult.setTextColor(Color.parseColor("#1B5E20"));
                    else tvSimulateResult.setTextColor(Color.parseColor("#B71C1C"));

                } catch (NumberFormatException e) {
                    tvSimulateResult.setText("Invalid format.");
                    tvSimulateResult.setTextColor(Color.parseColor("#B71C1C"));
                }
            }
        });
    }

    private void setupBalanceSync() {
        balanceListener = balanceRef.addSnapshotListener((value, error) -> {
            if (value != null && value.exists() && isAdded()) {
                Double bal = value.getDouble("balance");
                lastKnownBalance = bal != null ? bal : 0;
                
                refreshEngineAndHeroUI();
            }
        });
    }

    private void setupGoalSync() {
        String userId = FirebaseAuth.getInstance().getUid();
        if (userId == null) return;

        goalListener = goalsRef.addSnapshotListener((value, error) -> {
            if (error != null || value == null || !isAdded()) return;
            goalList.clear();
            for (QueryDocumentSnapshot doc : value) {
                SavingsGoal goal = doc.toObject(SavingsGoal.class);
                goalList.add(goal);
            }
            
            if (layoutGoalsSection != null) {
                layoutGoalsSection.setVisibility(goalList.isEmpty() ? View.GONE : View.VISIBLE);
            }
            
            goalAdapter.notifyDataSetChanged();
        });
    }

    private void setupRealTimeSync() {
        syncListener = transactionsRef.orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Log.w("Firestore", "Listen failed.", error);
                        return;
                    }
                    if (!isAdded()) return;

                    double totalRemainingDebt = 0;
                    double todaySpent = 0;

                    Calendar calNow = Calendar.getInstance();
                    int todayYear = calNow.get(Calendar.YEAR);
                    int todayDay = calNow.get(Calendar.DAY_OF_YEAR);

                    recentPreviewList.clear();
                    int count = 0;

                    if (value != null) {
                        // Relational tracking for Debt
                        java.util.Map<String, Double> paymentMap = new java.util.HashMap<>();

                        // First pass: aggregate payments
                        for (QueryDocumentSnapshot doc : value) {
                            Expense exp = doc.toObject(Expense.class);
                            if ("Debt Payment".equals(exp.type)) {
                                paymentMap.put(exp.category, paymentMap.getOrDefault(exp.category, 0.0) + exp.amount);
                            }
                        }

                        // Second pass: calculate remaining debt
                        for (QueryDocumentSnapshot doc : value) {
                            Expense exp = doc.toObject(Expense.class);
                            
                            if (exp.type != null) {
                                switch (exp.type) {
                                    case "Debt":
                                        double paid = paymentMap.getOrDefault(exp.category, 0.0);
                                        totalRemainingDebt += Math.max(0, exp.amount - paid);
                                        break;
                                    case "Income":
                                    case "Debt Payment":
                                    default:
                                        if (isToday(exp.timestamp, todayYear, todayDay) && !"Income".equals(exp.type) && !"Debt".equals(exp.type)) {
                                            todaySpent += exp.amount;
                                        }
                                        break;
                                }
                            }

                            if (count < 3) {
                                recentPreviewList.add(exp);
                                count++;
                            }
                        }
                    }

                    lastKnownRemainingDebt = totalRemainingDebt;
                    tvDailySpent.setText(CurrencyUtils.formatCurrency(todaySpent));
                    adapter.notifyDataSetChanged();
                    
                    refreshEngineAndHeroUI();
                });
    }

    private void refreshEngineAndHeroUI() {
        engine.updateBaseFinances(lastKnownBalance, lastKnownRemainingDebt);
        
        double safeToSpend = engine.getSafeToSpend();
        tvSafeToSpend.setText(CurrencyUtils.formatCurrency(safeToSpend));
        tvCurrentBalance.setText(CurrencyUtils.formatCurrency(lastKnownBalance));

        String warning = engine.getStatusWarning();
        tvWarningText.setText(warning);

        if (warning.startsWith("CRITICAL")) {
            tvSafeToSpend.setTextColor(Color.parseColor("#B71C1C"));
            tvWarningText.setTextColor(Color.parseColor("#B71C1C"));
        } else if (warning.startsWith("WARNING")) {
            tvSafeToSpend.setTextColor(Color.parseColor("#E65100")); // Orange
            tvWarningText.setTextColor(Color.parseColor("#E65100"));
        } else {
            tvSafeToSpend.setTextColor(Color.parseColor("#1B5E20")); // Green
            tvWarningText.setTextColor(Color.parseColor("#1B5E20"));
        }
    }

    private boolean isToday(long timestamp, int todayYear, int todayDay) {
        Calendar calExp = Calendar.getInstance();
        calExp.setTimeInMillis(timestamp);
        return calExp.get(Calendar.YEAR) == todayYear && calExp.get(Calendar.DAY_OF_YEAR) == todayDay;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (syncListener != null) syncListener.remove();
        if (goalListener != null) goalListener.remove();
        if (balanceListener != null) balanceListener.remove();
    }
}