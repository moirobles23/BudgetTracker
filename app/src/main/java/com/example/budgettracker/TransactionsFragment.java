package com.example.budgettracker;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.ArrayList;

public class TransactionsFragment extends Fragment {

    private RecyclerView rvAllTransactions;
    private LinearLayout layoutEmptyState;

    private ArrayList<Expense> transactionList;
    private TransactionAdapter adapter;

    private FirebaseFirestore db;
    private CollectionReference transactionsRef;
    private CollectionReference debtsRef;
    private ListenerRegistration syncListener;

    private final String[] catExpenses = Constants.CAT_EXPENSES;
    private final String[] catIncome = Constants.CAT_INCOME;
    private final String[] catDebt = Constants.CAT_DEBT;
    private final String[] catSavings = Constants.CAT_SAVINGS;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_transactions, container, false);

        rvAllTransactions = view.findViewById(R.id.rvAllTransactions);
        layoutEmptyState = view.findViewById(R.id.layoutEmptyState);

        transactionList = new ArrayList<>();
        adapter = new TransactionAdapter(transactionList);
        rvAllTransactions.setLayoutManager(new LinearLayoutManager(getContext()));
        rvAllTransactions.setAdapter(adapter);

        db = FirebaseFirestore.getInstance();
        String userId = FirebaseAuth.getInstance().getUid();
        if (userId != null) {
            transactionsRef = db.collection("users").document(userId).collection("transactions");
            debtsRef = db.collection("users").document(userId).collection("debts");
        }

        if (transactionsRef != null) {
            setupCloudSync();
        }

        return view;
    }

    private void setupCloudSync() {
        // We listen to the shared activity log (transactions collection)
        syncListener = transactionsRef.orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Log.w("Firestore", "Listen failed.", error);
                        return;
                    }
                    if (!isAdded()) return;

                    transactionList.clear();
                    if (value != null) {
                        for (QueryDocumentSnapshot doc : value) {
                            Expense exp = doc.toObject(Expense.class);
                            exp.id = doc.getId();
                            transactionList.add(exp);
                        }
                    }
                    adapter.notifyDataSetChanged();
                    updateUIState();
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (syncListener != null) {
            syncListener.remove();
        }
    }

    // This logic is now handled globally in MainActivity, 
    // but the snippet provided requires it here or integrated.
    // The user's provided code for TransactionsFragment includes the sheet logic.
    // I will integrate the relational logic into showTransactionSheet.

    public void showTransactionSheet() {
        BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(getContext());
        View view = LayoutInflater.from(getContext()).inflate(R.layout.bottom_sheet_transaction, null);
        bottomSheetDialog.setContentView(view);

        MaterialButtonToggleGroup toggleRecordType = view.findViewById(R.id.toggleRecordType);
        ChipGroup chipGroupCategory = view.findViewById(R.id.chipGroupCategory);
        EditText etAmount = view.findViewById(R.id.etAmount);
        EditText etNote = view.findViewById(R.id.etNote);
        Button btnSaveRecord = view.findViewById(R.id.btnSaveRecord);

        LinearLayout layoutDebtTerms = view.findViewById(R.id.layoutDebtTerms);
        LinearLayout gridDebtTerms = view.findViewById(R.id.gridDebtTerms);
        SwitchMaterial switchDebtAction = view.findViewById(R.id.switchDebtAction);
        
        AutoCompleteTextView actvDebtMonths = view.findViewById(R.id.actvDebtMonths);
        AutoCompleteTextView actvDebtDueDate = view.findViewById(R.id.actvDebtDueDate);
        EditText etDebtInterest = view.findViewById(R.id.etDebtInterest);

        // Programmatic Dropdowns
        String[] monthsTerm = new String[12];
        for (int i = 0; i < 12; i++) monthsTerm[i] = String.valueOf(i + 1);
        actvDebtMonths.setAdapter(new ArrayAdapter<>(getContext(), android.R.layout.simple_dropdown_item_1line, monthsTerm));

        String[] dueDates = new String[31];
        for (int i = 0; i < 31; i++) dueDates[i] = String.valueOf(i + 1);
        actvDebtDueDate.setAdapter(new ArrayAdapter<>(getContext(), android.R.layout.simple_dropdown_item_1line, dueDates));

        populateChips(chipGroupCategory, catExpenses);

        toggleRecordType.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                if (checkedId == R.id.btnExpense) {
                    populateChips(chipGroupCategory, catExpenses);
                    layoutDebtTerms.setVisibility(View.GONE);
                } else if (checkedId == R.id.btnIncome) {
                    populateChips(chipGroupCategory, catIncome);
                    layoutDebtTerms.setVisibility(View.GONE);
                } else if (checkedId == R.id.btnDebt) {
                    populateChips(chipGroupCategory, catDebt);
                    layoutDebtTerms.setVisibility(View.VISIBLE);
                } else if (checkedId == R.id.btnSavings) {
                    populateChips(chipGroupCategory, catSavings);
                    layoutDebtTerms.setVisibility(View.GONE);
                }
            }
        });

        switchDebtAction.setOnCheckedChangeListener((buttonView, isChecked) -> {
            gridDebtTerms.setVisibility(isChecked ? View.GONE : View.VISIBLE);
        });

        btnSaveRecord.setOnClickListener(v -> {
            int checkedTypeId = toggleRecordType.getCheckedButtonId();
            int checkedChipId = chipGroupCategory.getCheckedChipId();
            
            double amount = 0;
            try { amount = Double.parseDouble(etAmount.getText().toString()); } catch (Exception ignored) {}

            if (checkedTypeId == View.NO_ID || checkedChipId == View.NO_ID || amount <= 0) {
                Toast.makeText(getContext(), "Complete all fields.", Toast.LENGTH_SHORT).show();
                return;
            }

            String type = "Expense";
            int months = 0; int dueDate = 0; double interest = 0;
            boolean isDebtPayment = false;

            if (checkedTypeId == R.id.btnIncome) type = "Income";
            if (checkedTypeId == R.id.btnSavings) type = "Savings";
            if (checkedTypeId == R.id.btnDebt) {
                isDebtPayment = switchDebtAction.isChecked();
                if (isDebtPayment) {
                    type = "Debt Payment";
                } else {
                    type = "Debt";
                    try { months = Integer.parseInt(actvDebtMonths.getText().toString()); } catch (Exception ignored) {}
                    try { dueDate = Integer.parseInt(actvDebtDueDate.getText().toString()); } catch (Exception ignored) {}
                    try { interest = Double.parseDouble(etDebtInterest.getText().toString()); } catch (Exception ignored) {}
                    
                    if (months <= 0 || dueDate < 1 || dueDate > 31) {
                        Toast.makeText(getContext(), "Select valid debt terms.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                }
            }

            Chip selectedChip = view.findViewById(checkedChipId);
            String category = selectedChip.getText().toString();
            String note = etNote.getText().toString().trim();

            Expense newRecord = new Expense(type, category, amount, System.currentTimeMillis(), note, months, dueDate, interest);
            
            // Relational Routing: "New Debt" goes to 'debts', everything else to 'transactions'
            CollectionReference targetCollection = (type.equals("Debt")) ? debtsRef : transactionsRef;
            
            targetCollection.add(newRecord)
                    .addOnSuccessListener(documentReference -> {
                        if (isAdded() && getContext() != null) {
                            Toast.makeText(getContext(), "Record synced.", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .addOnFailureListener(e -> {
                        if (isAdded() && getContext() != null) {
                            Toast.makeText(getContext(), "Sync failed.", Toast.LENGTH_SHORT).show();
                        }
                    });
            
            bottomSheetDialog.dismiss();
        });

        bottomSheetDialog.show();
    }

    private void populateChips(ChipGroup group, String[] categories) {
        group.removeAllViews();
        for (String category : categories) {
            Chip chip = new Chip(getContext());
            chip.setText(category);
            chip.setCheckable(true);
            chip.setClickable(true);
            group.addView(chip);
        }
        if (group.getChildCount() > 0) {
            ((Chip) group.getChildAt(0)).setChecked(true);
        }
    }

    private void updateUIState() {
        if (transactionList.isEmpty()) {
            layoutEmptyState.setVisibility(View.VISIBLE);
            rvAllTransactions.setVisibility(View.GONE);
        } else {
            layoutEmptyState.setVisibility(View.GONE);
            rvAllTransactions.setVisibility(View.VISIBLE);
        }
    }
}