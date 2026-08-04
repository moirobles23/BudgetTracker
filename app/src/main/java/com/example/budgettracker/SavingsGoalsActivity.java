package com.example.budgettracker;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

public class SavingsGoalsActivity extends AppCompatActivity implements SavingsGoalAdapter.OnGoalInteractionListener {

    private TextView tvEmptyState, tvTotalPortfolioValue;
    private SavingsGoalAdapter adapter;
    private List<SavingsGoal> goalList;
    private CollectionReference goalsRef;
    private ListenerRegistration syncListener;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_savings_goals);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        RecyclerView rvSavingsGoals = findViewById(R.id.rvSavingsGoals);
        tvEmptyState = findViewById(R.id.tvEmptyState);
        tvTotalPortfolioValue = findViewById(R.id.tvTotalPortfolioValue);
        FloatingActionButton fabAddGoal = findViewById(R.id.fabAddGoal);

        goalList = new ArrayList<>();
        adapter = new SavingsGoalAdapter(goalList, this);
        rvSavingsGoals.setLayoutManager(new LinearLayoutManager(this));
        rvSavingsGoals.setAdapter(adapter);

        String userId = FirebaseAuth.getInstance().getUid();
        if (userId != null) {
            goalsRef = FirebaseFirestore.getInstance().collection("users").document(userId).collection("savings_goals");
            setupRealTimeSync();
        }

        fabAddGoal.setOnClickListener(v -> showGoalSheet(null));
    }

    private void setupRealTimeSync() {
        syncListener = goalsRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Log.w("SavingsGoals", "Listen failed.", error);
                        return;
                    }

                    goalList.clear();
                    double totalPortfolio = 0;
                    if (value != null) {
                        for (QueryDocumentSnapshot doc : value) {
                            SavingsGoal goal = doc.toObject(SavingsGoal.class);
                            goal.setId(doc.getId());
                            goalList.add(goal);
                            totalPortfolio += goal.getCurrentAmount();
                        }
                    }
                    
                    tvTotalPortfolioValue.setText(String.format(Locale.getDefault(), "₱%.2f", totalPortfolio));
                    adapter.notifyDataSetChanged();
                    tvEmptyState.setVisibility(goalList.isEmpty() ? View.VISIBLE : View.GONE);
                });
    }

    private void showGoalSheet(@Nullable SavingsGoal existingGoal) {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = LayoutInflater.from(this).inflate(R.layout.bottom_sheet_new_goal, null);
        dialog.setContentView(view);

        TextView tvTitle = view.findViewById(R.id.tvSheetTitle);
        EditText etGoalName = view.findViewById(R.id.etGoalName);
        EditText etTargetAmount = view.findViewById(R.id.etTargetAmount);
        TextInputLayout tilTargetAmount = view.findViewById(R.id.tilTargetAmount);
        MaterialCheckBox cbTargetless = view.findViewById(R.id.cbTargetless);
        MaterialButton btnSave = view.findViewById(R.id.btnCreateGoal);

        // REACTIVE UI BINDING: Handle Target Amount field visibility
        cbTargetless.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                tilTargetAmount.setVisibility(View.GONE);
                tilTargetAmount.setEnabled(false);
            } else {
                tilTargetAmount.setVisibility(View.VISIBLE);
                tilTargetAmount.setEnabled(true);
            }
        });

        if (existingGoal != null) {
            tvTitle.setText("Edit Savings Goal");
            etGoalName.setText(existingGoal.getGoalName());
            cbTargetless.setChecked(existingGoal.isTargetless());
            if (!existingGoal.isTargetless()) {
                etTargetAmount.setText(String.valueOf(existingGoal.getTargetAmount()));
            }
            btnSave.setText("Update Goal");
        }

        btnSave.setOnClickListener(v -> {
            String name = etGoalName.getText().toString().trim();
            boolean isTargetless = cbTargetless.isChecked();
            String targetStr = etTargetAmount.getText().toString().trim();

            if (TextUtils.isEmpty(name) || (!isTargetless && TextUtils.isEmpty(targetStr))) {
                Toast.makeText(this, "Please fill all required fields", Toast.LENGTH_SHORT).show();
                return;
            }

            double target = isTargetless ? 0 : Double.parseDouble(targetStr);
            String userId = FirebaseAuth.getInstance().getUid();

            if (userId != null) {
                btnSave.setEnabled(false);
                btnSave.setText("Saving...");

                if (existingGoal == null) {
                    SavingsGoal newGoal = new SavingsGoal(null, name, 0, target, userId, Timestamp.now(), isTargetless);
                    goalsRef.add(newGoal).addOnSuccessListener(ref -> dialog.dismiss());
                } else {
                    goalsRef.document(existingGoal.getId())
                            .update("goalName", name, "targetAmount", target, "isTargetless", isTargetless)
                            .addOnSuccessListener(aVoid -> dialog.dismiss());
                }
            }
        });

        dialog.show();
    }

    @Override
    public void onEditClick(SavingsGoal goal) {
        showGoalSheet(goal);
    }

    @Override
    public void onDeleteClick(SavingsGoal goal) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Goal")
                .setMessage("Are you sure? " + CurrencyUtils.formatCurrency(goal.getCurrentAmount()) + " will be returned to your main balance.")
                .setPositiveButton("Delete", (dialog, which) -> {
                    String userId = FirebaseAuth.getInstance().getUid();
                    if (userId == null) return;

                    FirebaseFirestore db = FirebaseFirestore.getInstance();
                    WriteBatch batch = db.batch();

                    // 1. Delete the goal
                    DocumentReference goalRef = goalsRef.document(goal.getId());
                    batch.delete(goalRef);

                    // 2. Return funds to main balance: users/{userId} (Document)
                    DocumentReference userRef = db.collection("users").document(userId);
                    batch.set(userRef, new HashMap<String, Object>() {{
                        put("balance", FieldValue.increment(goal.getCurrentAmount()));
                    }}, SetOptions.merge());

                    batch.commit().addOnSuccessListener(aVoid -> {
                        Toast.makeText(this, "Goal deleted and funds returned.", Toast.LENGTH_SHORT).show();
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (syncListener != null) {
            syncListener.remove();
        }
    }
}