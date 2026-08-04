package com.example.budgettracker;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

public class DebtDetailsActivity extends AppCompatActivity {

    private String category;
    private double originalAmount, interestRate;
    private int durationMonths, dueDate;
    private double currentBaseBalance = 0;

    private TextView tvDetailCategory, tvDetailRemaining, tvDetailPrincipal, tvDetailInterest, tvDetailDuration, tvDetailDue;
    private RecyclerView rvLedger;
    private TransactionAdapter ledgerAdapter;
    private List<Expense> paymentHistory;
    
    private CircularProgressIndicator loadingIndicator;
    private LinearLayout emptyStateLayout;
    private MaterialButton btnPaid;

    private ListenerRegistration ledgerListener, balanceListener;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_debt_details);

        View appBarLayout = findViewById(R.id.appBarLayout);
        ViewCompat.setOnApplyWindowInsetsListener(appBarLayout, (v, windowInsets) -> {
            Insets systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, systemBars.top, 0, 0);
            return windowInsets;
        });

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        // Extract Intent Extras
        category = getIntent().getStringExtra("category");
        originalAmount = getIntent().getDoubleExtra("originalAmount", 0);
        interestRate = getIntent().getDoubleExtra("interestRate", 0);
        durationMonths = getIntent().getIntExtra("durationMonths", 0);
        dueDate = getIntent().getIntExtra("dueDate", 0);

        initializeViews();
        setupLedger();
        startRealTimeSync();
    }

    private void initializeViews() {
        tvDetailCategory = findViewById(R.id.tvDetailCategory);
        tvDetailRemaining = findViewById(R.id.tvDetailRemaining);
        tvDetailPrincipal = findViewById(R.id.tvDetailPrincipal);
        tvDetailInterest = findViewById(R.id.tvDetailInterest);
        tvDetailDuration = findViewById(R.id.tvDetailDuration);
        tvDetailDue = findViewById(R.id.tvDetailDue);
        loadingIndicator = findViewById(R.id.loadingIndicator);
        emptyStateLayout = findViewById(R.id.emptyStateLayout);
        btnPaid = findViewById(R.id.btnPaid);

        tvDetailCategory.setText(category);
        tvDetailPrincipal.setText(String.format(Locale.getDefault(), "₱%.2f", originalAmount));
        tvDetailInterest.setText(String.format(Locale.getDefault(), "%.2f%%", interestRate));
        tvDetailDuration.setText(String.format(Locale.getDefault(), "%d Months", durationMonths));
        tvDetailDue.setText(String.format(Locale.getDefault(), "Every %d%s", dueDate, getDayOfMonthSuffix(dueDate)));

        btnPaid.setOnClickListener(v -> launchPaymentSheet());
    }

    private void launchPaymentSheet() {
        // Construct a temporary Expense object for the sheet to use
        double totalPaidSoFar = 0;
        for (Expense p : paymentHistory) totalPaidSoFar += p.amount;
        int monthsPaid = paymentHistory.size();

        Expense currentDebtState = new Expense("Debt", category, originalAmount, 0, "", durationMonths, dueDate, interestRate);
        currentDebtState.totalPaid = totalPaidSoFar;
        currentDebtState.monthsPaid = monthsPaid;

        PaymentBottomSheet bottomSheet = new PaymentBottomSheet(currentDebtState, currentBaseBalance, (amount, timestamp) -> {
            executeTripleWriteLedger(amount, timestamp);
        });
        bottomSheet.show(getSupportFragmentManager(), "PAYMENT_SHEET");
    }

    private void executeTripleWriteLedger(double amount, long timestamp) {
        final Context appContext = getApplicationContext();
        String uId = FirebaseAuth.getInstance().getUid();
        if (uId == null) return;

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        WriteBatch batch = db.batch();

        // 1. DEDUCT from User Balance
        DocumentReference userRef = db.collection("users").document(uId);
        batch.update(userRef, "balance", FieldValue.increment(-amount));

        // 2. APPEND to Ledger (transactions)
        DocumentReference logRef = db.collection("users").document(uId).collection("transactions").document();
        Expense payment = new Expense(
            "Debt Payment",
            category,
            amount,
            timestamp,
            "Recorded payment for " + category,
            0, 0, 0
        );
        batch.set(logRef, payment);

        Toast.makeText(appContext, "Recording payment...", Toast.LENGTH_SHORT).show();

        batch.commit().addOnSuccessListener(aVoid -> {
            Toast.makeText(appContext, "Payment Successful. Ledger updated.", Toast.LENGTH_SHORT).show();
        }).addOnFailureListener(e -> {
            Toast.makeText(appContext, "Payment Failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        });
    }

    private String getDayOfMonthSuffix(int n) {
        if (n >= 11 && n <= 13) return "th";
        switch (n % 10) {
            case 1:  return "st";
            case 2:  return "nd";
            case 3:  return "rd";
            default: return "th";
        }
    }

    private void setupLedger() {
        rvLedger = findViewById(R.id.rvLedger);
        paymentHistory = new ArrayList<>();
        ledgerAdapter = new TransactionAdapter(paymentHistory);
        rvLedger.setLayoutManager(new LinearLayoutManager(this));
        rvLedger.setAdapter(ledgerAdapter);
    }

    private void startRealTimeSync() {
        String uId = FirebaseAuth.getInstance().getUid();
        if (uId == null || category == null) return;

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        // 1. Balance Listener (for guardrails)
        balanceListener = db.collection("users").document(uId)
                .addSnapshotListener((value, error) -> {
                    if (value != null && value.exists()) {
                        Double bal = value.getDouble("balance");
                        currentBaseBalance = bal != null ? bal : 0;
                    }
                });

        // 2. Ledger Listener (updates history and summary card)
        loadingIndicator.setVisibility(View.VISIBLE);
        ledgerListener = db.collection("users").document(uId).collection("transactions")
                .whereEqualTo("type", "Debt Payment")
                .whereEqualTo("category", category)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener((queryDocumentSnapshots, e) -> {
                    loadingIndicator.setVisibility(View.GONE);
                    if (e != null) {
                        String errorMessage = "Error fetching payments: " + e.getMessage();
                        if (e.getMessage() != null && e.getMessage().contains("index")) {
                            errorMessage = "Firestore index required. Please check the logs (Logcat) for the creation link.";
                        }
                        android.util.Log.e("FirestoreError", "Query failed", e);
                        Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show();
                        return;
                    }

                    paymentHistory.clear();
                    double totalPaidLocal = 0;
                    if (queryDocumentSnapshots != null) {
                        for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                            Expense exp = doc.toObject(Expense.class);
                            paymentHistory.add(exp);
                            totalPaidLocal += exp.amount;
                        }
                    }
                    
                    // Update Summary Card instantly
                    double remaining = originalAmount - totalPaidLocal;
                    tvDetailRemaining.setText(String.format(Locale.getDefault(), "₱%.2f Remaining", remaining));
                    
                    if (paymentHistory.isEmpty()) {
                        emptyStateLayout.setVisibility(View.VISIBLE);
                        rvLedger.setVisibility(View.GONE);
                    } else {
                        emptyStateLayout.setVisibility(View.GONE);
                        rvLedger.setVisibility(View.VISIBLE);
                        ledgerAdapter.notifyDataSetChanged();
                    }
                });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (ledgerListener != null) ledgerListener.remove();
        if (balanceListener != null) balanceListener.remove();
    }
}