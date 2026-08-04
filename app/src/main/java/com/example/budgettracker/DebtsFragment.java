package com.example.budgettracker;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class DebtsFragment extends Fragment {

    private TextView tvTotalRemainingDebt, tvMonthlyPayout;
    private RecyclerView rvDebts;
    private DebtAdapter adapter;
    private ArrayList<Expense> debtList;

    private CollectionReference transactionsRef;
    private CollectionReference debtsRef;
    private ListenerRegistration syncListener;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_debts, container, false);

        tvTotalRemainingDebt = view.findViewById(R.id.tvTotalRemainingDebt);
        tvMonthlyPayout = view.findViewById(R.id.tvMonthlyPayout);
        rvDebts = view.findViewById(R.id.rvDebts);

        debtList = new ArrayList<>();
        adapter = new DebtAdapter(debtList);
        rvDebts.setLayoutManager(new LinearLayoutManager(getContext()));
        rvDebts.setAdapter(adapter);

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String userId = FirebaseAuth.getInstance().getUid();
        if (userId != null) {
            transactionsRef = db.collection("users").document(userId).collection("transactions");
            debtsRef = db.collection("users").document(userId).collection("debts");
        }

        if (transactionsRef != null) {
            setupRealTimeSync();
        }

        return view;
    }

    private void setupRealTimeSync() {
        syncListener = debtsRef.addSnapshotListener((debtValue, debtError) -> {
            if (debtError != null) return;

            transactionsRef.addSnapshotListener((transValue, transError) -> {
                if (transError != null || !isAdded()) return;

                Map<String, Double> paymentMap = new HashMap<>();
                Map<String, Integer> monthsPaidMap = new HashMap<>();

                if (transValue != null) {
                    for (QueryDocumentSnapshot doc : transValue) {
                        Expense exp = doc.toObject(Expense.class);
                        if ("Debt Payment".equals(exp.type)) {
                            paymentMap.put(exp.category, paymentMap.getOrDefault(exp.category, 0.0) + exp.amount);
                            monthsPaidMap.put(exp.category, monthsPaidMap.getOrDefault(exp.category, 0) + 1);
                        }
                    }
                }

                debtList.clear();
                double grandTotalRemaining = 0;
                double monthlyPayoutTotal = 0;

                if (debtValue != null) {
                    for (QueryDocumentSnapshot doc : debtValue) {
                        Expense debt = doc.toObject(Expense.class);
                        debt.id = doc.getId();

                        double paidAmount = paymentMap.getOrDefault(debt.category, 0.0);
                        int monthsPaid = monthsPaidMap.getOrDefault(debt.category, 0);

                        // Principal remaining
                        double remaining = debt.amount - paidAmount;
                        
                        if (remaining > 0) {
                            debt.totalPaid = paidAmount; // Locally stored for UI
                            debt.monthsPaid = monthsPaid;
                            debtList.add(debt);
                            grandTotalRemaining += remaining;

                            // CALCULATION: Fixed monthly installment (Principal + Interest)
                            double monthly = (debt.amount / debt.durationMonths) * (1 + (debt.interestRate / 100));
                            monthlyPayoutTotal += monthly;
                        }
                    }
                }

                tvTotalRemainingDebt.setText(String.format(Locale.getDefault(), "₱%.2f", grandTotalRemaining));
                tvMonthlyPayout.setText(String.format(Locale.getDefault(), "₱%.2f", monthlyPayoutTotal));
                adapter.notifyDataSetChanged();
            });
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (syncListener != null) syncListener.remove();
    }
}