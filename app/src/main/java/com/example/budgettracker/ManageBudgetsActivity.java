package com.example.budgettracker;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ManageBudgetsActivity extends AppCompatActivity {

    private LinearLayout layoutBudgetContainer;
    private Button btnSaveBudgets;
    private CollectionReference budgetsRef;
    private final Map<String, EditText> inputMap = new HashMap<>();
    private final Map<String, TextInputLayout> tilMap = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_budgets);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        layoutBudgetContainer = findViewById(R.id.layoutBudgetContainer);
        btnSaveBudgets = findViewById(R.id.btnSaveBudgets);

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String userId = FirebaseAuth.getInstance().getUid();
        if (userId != null) {
            budgetsRef = db.collection("users").document(userId).collection("budgets");
            loadExistingBudgets();
        }

        btnSaveBudgets.setOnClickListener(v -> saveAllBudgets());
    }

    private void loadExistingBudgets() {
        if (budgetsRef == null) return;
        
        budgetsRef.get().addOnSuccessListener(queryDocumentSnapshots -> {
            Map<String, Double> existingBudgets = new HashMap<>();
            for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                Budget budget = doc.toObject(Budget.class);
                existingBudgets.put(budget.category, budget.targetAmount);
            }
            
            fetchCustomCategoriesAndPopulate(existingBudgets);
        });
    }

    private void fetchCustomCategoriesAndPopulate(Map<String, Double> existingBudgets) {
        String uId = FirebaseAuth.getInstance().getUid();
        if (uId == null) {
            populateUI(existingBudgets, new ArrayList<>());
            return;
        }

        FirebaseFirestore.getInstance().collection("users").document(uId).collection("custom_categories")
            .whereEqualTo("transactionType", "Expense")
            .get()
            .addOnSuccessListener(snapshots -> {
                List<String> customExpenses = new ArrayList<>();
                for (QueryDocumentSnapshot doc : snapshots) {
                    customExpenses.add(doc.getString("name"));
                }
                populateUI(existingBudgets, customExpenses);
            });
    }

    private void populateUI(Map<String, Double> existingBudgets, List<String> customExpenses) {
        layoutBudgetContainer.removeAllViews();
        inputMap.clear();
        tilMap.clear();
        
        List<String> allExpenses = new ArrayList<>();
        for (String s : Constants.CAT_EXPENSES) allExpenses.add(s);
        allExpenses.addAll(customExpenses);

        for (String category : allExpenses) {
            // MD3 REFACTOR: Use TextInputLayout with OutlinedBox style
            TextInputLayout textInputLayout = new TextInputLayout(this, null, com.google.android.material.R.style.Widget_Material3_TextInputLayout_OutlinedBox);
            textInputLayout.setHint(category + " Target (₱)");
            textInputLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
            // Default corner radius is usually 4dp-8dp in MD3, no need to force if resource is missing

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            params.setMargins(0, 0, 0, 48); // Increased spacing
            textInputLayout.setLayoutParams(params);

            TextInputEditText editText = new TextInputEditText(textInputLayout.getContext());
            editText.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            editText.setTextSize(18);
            
            Double existingValue = existingBudgets.get(category);
            if (existingValue != null) {
                editText.setText(String.format(java.util.Locale.getDefault(), "%.2f", existingValue));
            }

            textInputLayout.addView(editText);
            layoutBudgetContainer.addView(textInputLayout);
            inputMap.put(category, editText);
            tilMap.put(category, textInputLayout);
        }
    }

    private void saveAllBudgets() {
        if (budgetsRef == null) return;

        boolean hasError = false;
        Map<String, Double> budgetsToSave = new HashMap<>();

        for (Map.Entry<String, EditText> entry : inputMap.entrySet()) {
            String category = entry.getKey();
            String val = entry.getValue().getText().toString().trim();
            TextInputLayout til = tilMap.get(category);
            
            if (til != null) {
                til.setError(null);
                til.setErrorEnabled(false);
            }

            try {
                if (val.isEmpty()) {
                    budgetsToSave.put(category, 0.0);
                } else {
                    double amount = Double.parseDouble(val);
                    budgetsToSave.put(category, amount);
                }
            } catch (Exception e) {
                if (til != null) {
                    til.setError("Invalid amount");
                    til.setErrorEnabled(true);
                }
                hasError = true;
            }
        }

        if (hasError) {
            Toast.makeText(this, "Please fix errors before saving.", Toast.LENGTH_SHORT).show();
            return;
        }

        for (Map.Entry<String, Double> entry : budgetsToSave.entrySet()) {
            Budget budget = new Budget(entry.getKey(), entry.getValue());
            budgetsRef.document(entry.getKey()).set(budget);
        }

        Toast.makeText(this, "All budget targets saved.", Toast.LENGTH_SHORT).show();
        finish();
    }
}