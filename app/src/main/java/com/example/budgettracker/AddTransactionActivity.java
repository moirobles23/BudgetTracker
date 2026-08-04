package com.example.budgettracker;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AddTransactionActivity extends AppCompatActivity {

    private View step1Container, step2Container;
    private TextView tvAmountDisplay;
    private TextInputEditText etNote, etInterestRate;
    private RecyclerView rvCategories, rvDates;
    private LinearLayout layoutDebtConfig;
    private View layoutRepeatRow, dividerRepeat;
    private GridLayout gridKeypad;
    private AutoCompleteTextView actvDebtMonths, actvDebtDueDate;
    private SwitchMaterial switchRepeatMonthly;
    private MaterialButtonToggleGroup toggleSavingsAction, toggleGroupType;
    private MaterialButton btnNext, btnSubmit;
    
    private String selectedType = "Expense";
    private String selectedCategory = "";
    private String selectedGoalId = "";
    private long selectedTimestamp = System.currentTimeMillis();
    private String currentAmountStr = "0";

    private final Map<String, SavingsGoal> goalMap = new HashMap<>();
    private ListenerRegistration customCategoriesListener, savingsGoalsListener;
    private CategoryAdapter categoryAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SharedPreferences prefs = getSharedPreferences("AppPrefs", MODE_PRIVATE);
        int themeMode = prefs.getInt("themeMode", 0);
        applyTheme(themeMode);

        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_add_transaction);

        // MANUAL INSET HANDLING
        View appBarLayout = findViewById(R.id.appBarLayout);
        ViewCompat.setOnApplyWindowInsetsListener(appBarLayout, (v, windowInsets) -> {
            Insets systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, systemBars.top, 0, 0);
            return windowInsets;
        });

        step1Container = findViewById(R.id.step1Container);
        step2Container = findViewById(R.id.step2Container);

        initializeUI();
        setupPersistentAdapter();
        setupKeypad();
        setupDateStrip();
        setupBackNavigation();
        loadCategories(true);
        startCustomCategoriesSync();
        startSavingsGoalsSync();
    }

    private void setupPersistentAdapter() {
        rvCategories = findViewById(R.id.rvCategories);
        rvCategories.setLayoutManager(new GridLayoutManager(this, 4));
        categoryAdapter = new CategoryAdapter(new ArrayList<>(), cat -> {
            selectedCategory = cat.getName();
            if (selectedType.equals("Savings")) {
                SavingsGoal g = goalMap.get(selectedCategory);
                if (g != null) selectedGoalId = g.getId();
            }
            btnNext.setEnabled(true);
            updateButtonState(btnNext);
        });
        rvCategories.setAdapter(categoryAdapter);
        btnNext.setEnabled(false);
        updateButtonState(btnNext);
    }

    private void updateButtonState(MaterialButton btn) {
        // MD3 STRICT DISABLED STATE: 12% onSurface container, 38% onSurface text
        if (btn.isEnabled()) {
            btn.setAlpha(1.0f);
        } else {
            // Programmatically applying MD3 disabled alpha if not in XML selector
            btn.setAlpha(0.38f); 
        }
    }

    private void setupBackNavigation() {
        OnBackPressedCallback callback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (step2Container.getVisibility() == View.VISIBLE) {
                    showStep1();
                } else {
                    finish();
                }
            }
        };
        getOnBackPressedDispatcher().addCallback(this, callback);
        
        Toolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> callback.handleOnBackPressed());
    }

    private void showStep1() {
        step1Container.setVisibility(View.VISIBLE);
        step2Container.setVisibility(View.GONE);
        btnNext.setVisibility(View.VISIBLE);
        btnSubmit.setVisibility(View.GONE);
        gridKeypad.setVisibility(View.GONE);
    }

    private void showStep2() {
        step1Container.setVisibility(View.GONE);
        step2Container.setVisibility(View.VISIBLE);
        btnNext.setVisibility(View.GONE);
        btnSubmit.setVisibility(View.VISIBLE);
        gridKeypad.setVisibility(View.VISIBLE);
    }

    private void applyTheme(int mode) {
        if (mode == 1) AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        else if (mode == 2) AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        else AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    private void initializeUI() {
        tvAmountDisplay = findViewById(R.id.tvAmountDisplay);
        etNote = findViewById(R.id.etNote);
        etInterestRate = findViewById(R.id.etInterestRate);
        rvDates = findViewById(R.id.rvDates);
        layoutDebtConfig = findViewById(R.id.layoutDebtConfig);
        layoutRepeatRow = findViewById(R.id.layoutRepeatRow);
        dividerRepeat = findViewById(R.id.dividerRepeat);
        actvDebtMonths = findViewById(R.id.actvDebtMonths);
        actvDebtDueDate = findViewById(R.id.actvDebtDueDate);
        switchRepeatMonthly = findViewById(R.id.switchRepeatMonthly);
        toggleSavingsAction = findViewById(R.id.toggleSavingsAction);
        toggleGroupType = findViewById(R.id.toggleGroupType);
        gridKeypad = findViewById(R.id.gridKeypad);
        btnNext = findViewById(R.id.btnNext);
        btnSubmit = findViewById(R.id.btnSubmit);

        // EXPOSED DROPDOWNS
        String[] monthsArr = new String[12];
        for (int i = 0; i < 12; i++) monthsArr[i] = (i + 1) + " Months";
        actvDebtMonths.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, monthsArr));

        String[] datesArr = new String[31];
        for (int i = 0; i < 31; i++) datesArr[i] = "Day " + (i + 1);
        actvDebtDueDate.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, datesArr));

        toggleGroupType.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                String oldType = selectedType;
                if (checkedId == R.id.btnTabExpense) selectedType = "Expense";
                else if (checkedId == R.id.btnTabIncome) selectedType = "Income";
                else if (checkedId == R.id.btnTabDebt) selectedType = "Debt";
                else if (checkedId == R.id.btnTabSavings) selectedType = "Savings";
                
                layoutDebtConfig.setVisibility(selectedType.equals("Debt") ? View.VISIBLE : View.GONE);
                toggleSavingsAction.setVisibility(selectedType.equals("Savings") ? View.VISIBLE : View.GONE);
                
                // HIDE Repeat monthly for DEBT only
                int repeatVisibility = selectedType.equals("Debt") ? View.GONE : View.VISIBLE;
                layoutRepeatRow.setVisibility(repeatVisibility);
                dividerRepeat.setVisibility(repeatVisibility);
                
                loadCategories(!oldType.equals(selectedType));
            }
        });

        // INPUT CONFLICT MANAGEMENT
        View.OnFocusChangeListener focusListener = (v, hasFocus) -> {
            if (hasFocus && step2Container.getVisibility() == View.VISIBLE) {
                gridKeypad.setVisibility(View.GONE);
            } else if (!hasFocus && step2Container.getVisibility() == View.VISIBLE) {
                if (!etNote.hasFocus() && !etInterestRate.hasFocus()) {
                    gridKeypad.setVisibility(View.VISIBLE);
                }
            }
        };
        etNote.setOnFocusChangeListener(focusListener);
        etInterestRate.setOnFocusChangeListener(focusListener);

        btnNext.setOnClickListener(v -> {
            if (selectedCategory.isEmpty()) {
                Snackbar.make(btnNext, "Please select a category to proceed.", Snackbar.LENGTH_LONG)
                        .setAnchorView(btnNext)
                        .show();
                return;
            }
            if (selectedType.equals("Debt")) {
                if (actvDebtMonths.getText().toString().isEmpty() || actvDebtDueDate.getText().toString().isEmpty()) {
                    Snackbar.make(btnNext, "Complete debt configuration.", Snackbar.LENGTH_LONG)
                            .setAnchorView(btnNext)
                            .show();
                    return;
                }
            }
            showStep2();
        });

        findViewById(R.id.btnPickDate).setOnClickListener(v -> showDatePicker());
        btnSubmit.setOnClickListener(v -> executeResilientSave());
    }

    private void showDatePicker() {
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText("Select Date")
                .setSelection(selectedTimestamp)
                .build();
        picker.addOnPositiveButtonClickListener(selection -> {
            if (selection != null) {
                selectedTimestamp = selection;
                setupDateStrip();
            }
        });
        picker.show(getSupportFragmentManager(), "DATE_PICKER");
    }

    private void setupKeypad() {
        for (int i = 0; i < gridKeypad.getChildCount(); i++) {
            View v = gridKeypad.getChildAt(i);
            if (v instanceof Button) {
                Button b = (Button) v;
                b.setOnClickListener(view -> {
                    String val = b.getText().toString();
                    if (currentAmountStr.equals("0") && !val.equals(".")) currentAmountStr = val;
                    else {
                        if (val.equals(".") && currentAmountStr.contains(".")) return;
                        currentAmountStr += val;
                    }
                    updateAmountDisplay();
                });
            }
        }
        findViewById(R.id.btnBackspace).setOnClickListener(v -> {
            if (currentAmountStr.length() > 1) currentAmountStr = currentAmountStr.substring(0, currentAmountStr.length() - 1);
            else currentAmountStr = "0";
            updateAmountDisplay();
        });
    }

    private void updateAmountDisplay() {
        tvAmountDisplay.setText(String.format(Locale.getDefault(), "₱%s", currentAmountStr));
    }

    private void setupDateStrip() {
        List<Long> dates = new ArrayList<>();
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(selectedTimestamp);
        cal.add(Calendar.DAY_OF_YEAR, -2);
        for (int i = 0; i < 5; i++) {
            dates.add(cal.getTimeInMillis());
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
        rvDates.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        rvDates.setAdapter(new DateAdapter(dates, d -> {
            selectedTimestamp = d;
            setupDateStrip();
        }));
    }

    private void loadCategories(boolean resetSelection) {
        if (resetSelection) {
            selectedCategory = "";
            btnNext.setEnabled(false);
            updateButtonState(btnNext);
        }
        
        if (selectedType.equals("Savings")) {
            fetchGoalsSync(); // Call sync instead of one-shot fetch
            return;
        }

        String[] cats;
        switch (selectedType) {
            case "Income": cats = Constants.CAT_INCOME; break;
            case "Debt": cats = Constants.CAT_DEBT; break;
            default: cats = Constants.CAT_EXPENSES; break;
        }

        List<Category> list = new ArrayList<>();
        Map<String, String> emojis = getEmojiMap();
        for (String s : cats) list.add(new Category(s, emojis.getOrDefault(s, "❓")));

        categoryAdapter.setItems(list, selectedCategory);

        String uId = FirebaseAuth.getInstance().getUid();
        if (uId != null) {
            FirebaseFirestore.getInstance().collection("users").document(uId).collection("custom_categories")
                .whereEqualTo("transactionType", selectedType)
                .get().addOnSuccessListener(snapshots -> {
                    for (QueryDocumentSnapshot doc : snapshots) {
                        Category custom = doc.toObject(Category.class);
                        custom.setId(doc.getId());
                        custom.setDefault(false);
                        list.add(custom);
                    }
                    categoryAdapter.setItems(list, selectedCategory);
                });
        }
    }

    private void fetchGoalsSync() {
        String uId = FirebaseAuth.getInstance().getUid();
        if (uId == null) return;

        FirebaseFirestore.getInstance().collection("users").document(uId).collection("savings_goals")
                .get().addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Category> goalList = new ArrayList<>();
                    goalMap.clear();
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        SavingsGoal goal = doc.toObject(SavingsGoal.class);
                        goal.setId(doc.getId());
                        goalMap.put(goal.getGoalName(), goal);
                        goalList.add(new Category(goal.getGoalName(), "🎯"));
                    }
                    if (goalList.isEmpty()) {
                        goalList.add(new Category("No Active Goals", "⚪"));
                        btnNext.setEnabled(false);
                        updateButtonState(btnNext);
                    } else {
                        if (!selectedCategory.isEmpty()) {
                            btnNext.setEnabled(true);
                            updateButtonState(btnNext);
                        }
                    }
                    categoryAdapter.setItems(goalList, selectedCategory);
                });
    }

    private Map<String, String> getEmojiMap() {
        Map<String, String> map = new HashMap<>();
        map.put("Gas", "⛽"); map.put("Wants", "🎁"); map.put("Family Support", "🏠");
        map.put("Tubig / Bills", "📑"); map.put("Food & Drinks", "🍔");
        map.put("Allowance", "💰"); map.put("Salary", "🏢"); map.put("Business", "📈");
        map.put("Cash Gift", "🧧"); map.put("Personal Loan", "🏦"); 
        map.put("Credit Card", "💳"); map.put("SPayLater (Shopee)", "🛍️");
        return map;
    }

    private void showAddCategoryDialog() {
        if (selectedType.equals("Savings")) {
            // CONTEXTUAL ROUTING: Directly to Goal creation sheet
            showGoalSheet();
            return;
        }

        View v = LayoutInflater.from(this).inflate(R.layout.dialog_add_category, null);
        TextInputLayout tlName = v.findViewById(R.id.tlCategoryName);
        TextInputLayout tlEmoji = v.findViewById(R.id.tlCategoryEmoji);
        if (tlEmoji.getEditText() != null) {
            tlEmoji.getEditText().setFilters(new InputFilter[]{new InputFilter.LengthFilter(2)});
        }

        new AlertDialog.Builder(this)
                .setTitle("New Category")
                .setView(v)
                .setPositiveButton("Add", (d, w) -> {
                    if (tlName.getEditText() != null && tlEmoji.getEditText() != null) {
                        String name = tlName.getEditText().getText().toString().trim();
                        String emoji = tlEmoji.getEditText().getText().toString().trim();
                        if (!name.isEmpty() && !emoji.isEmpty()) saveCustomCategory(name, emoji);
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void showGoalSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = LayoutInflater.from(this).inflate(R.layout.bottom_sheet_new_goal, findViewById(android.R.id.content), false);
        dialog.setContentView(view);

        EditText etGoalName = view.findViewById(R.id.etGoalName);
        EditText etTargetAmount = view.findViewById(R.id.etTargetAmount);
        TextInputLayout tilTargetAmount = view.findViewById(R.id.tilTargetAmount);
        MaterialCheckBox cbTargetless = view.findViewById(R.id.cbTargetless);
        MaterialButton btnSave = view.findViewById(R.id.btnCreateGoal);

        cbTargetless.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                tilTargetAmount.setVisibility(View.GONE);
                tilTargetAmount.setEnabled(false);
            } else {
                tilTargetAmount.setVisibility(View.VISIBLE);
                tilTargetAmount.setEnabled(true);
            }
        });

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

                SavingsGoal newGoal = new SavingsGoal(null, name, 0, target, userId, Timestamp.now(), isTargetless);
                FirebaseFirestore.getInstance().collection("users").document(userId).collection("savings_goals")
                        .add(newGoal).addOnSuccessListener(ref -> {
                            dialog.dismiss();
                            // Real-time listener will pick this up immediately
                        });
            }
        });

        dialog.show();
    }

    private void saveCustomCategory(String name, String emoji) {
        String uId = FirebaseAuth.getInstance().getUid();
        if (uId == null) return;
        Map<String, Object> data = new HashMap<>();
        data.put("name", name); data.put("emoji", emoji); data.put("transactionType", selectedType);
        FirebaseFirestore.getInstance().collection("users").document(uId).collection("custom_categories").add(data)
                .addOnSuccessListener(ref -> loadCategories(false));
    }

    private void executeResilientSave() {
        final double amount = Double.parseDouble(currentAmountStr);
        if (amount <= 0) return;
        final String uId = FirebaseAuth.getInstance().getUid();
        if (uId == null) return;

        // OPTIMISTIC UI: Surrogate context via getApplicationContext()
        final Context appContext = getApplicationContext();
        Toast.makeText(appContext, "Saving...", Toast.LENGTH_SHORT).show();
        
        int months = 0; int due = 0; double interest = 0;
        if (selectedType.equals("Debt")) {
            try {
                String mStr = actvDebtMonths.getText().toString().replaceAll("[^0-9]", "");
                String dStr = actvDebtDueDate.getText().toString().replaceAll("[^0-9]", "");
                months = Integer.parseInt(mStr);
                due = Integer.parseInt(dStr);
                if (etInterestRate.getText() != null) {
                    interest = Double.parseDouble(etInterestRate.getText().toString());
                }
            } catch (Exception ignored) {}
        }

        String note = etNote.getText() != null ? etNote.getText().toString().trim() : "";
        if (switchRepeatMonthly.isChecked()) note = "[Monthly] " + note;

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        WriteBatch batch = db.batch();
        
        Expense rec = new Expense(selectedType, selectedCategory, amount, selectedTimestamp, note, months, due, interest);
        
        // 1. ATOMIC TRIPLE-WRITE: Record Transaction
        DocumentReference transRef = db.collection("users").document(uId).collection("transactions").document();
        batch.set(transRef, rec);
        
        if (selectedType.equals("Debt")) {
            DocumentReference debtRef = db.collection("users").document(uId).collection("debts").document();
            batch.set(debtRef, rec);
        }

        final double balAdj;
        if (selectedType.equals("Income")) {
            balAdj = amount;
        } else if (selectedType.equals("Savings")) {
            boolean isDep = toggleSavingsAction.getCheckedButtonId() == R.id.btnDeposit;
            balAdj = isDep ? -amount : amount;
            
            // 2. ATOMIC TRIPLE-WRITE: Update Goal Progress
            if (!selectedGoalId.isEmpty()) {
                DocumentReference goalRef = db.collection("users").document(uId).collection("savings_goals").document(selectedGoalId);
                batch.update(goalRef, "currentAmount", FieldValue.increment(isDep ? amount : -amount));
            }
        } else if (selectedType.equals("Debt")) {
            balAdj = 0;
        } else {
            balAdj = -amount; // Standard Expense
        }

        // 3. ATOMIC TRIPLE-WRITE: Deduct from Global Base Balance
        DocumentReference userRef = db.collection("users").document(uId);
        batch.set(userRef, new HashMap<String, Object>() {{ put("balance", FieldValue.increment(balAdj)); }}, SetOptions.merge());

        batch.commit()
            .addOnSuccessListener(aVoid -> Toast.makeText(appContext, "Record Saved", Toast.LENGTH_SHORT).show())
            .addOnFailureListener(e -> Toast.makeText(appContext, "Sync Failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
        
        finish();
    }

    private void startCustomCategoriesSync() {
        String uId = FirebaseAuth.getInstance().getUid();
        if (uId == null) return;
        customCategoriesListener = FirebaseFirestore.getInstance().collection("users").document(uId).collection("custom_categories")
                .addSnapshotListener((value, error) -> { if (error == null) loadCategories(false); });
    }

    private void startSavingsGoalsSync() {
        String uId = FirebaseAuth.getInstance().getUid();
        if (uId == null) return;
        savingsGoalsListener = FirebaseFirestore.getInstance().collection("users").document(uId).collection("savings_goals")
                .addSnapshotListener((value, error) -> { 
                    if (error == null && selectedType.equals("Savings")) loadCategories(false); 
                });
    }

    @Override protected void onDestroy() { 
        super.onDestroy(); 
        if (customCategoriesListener != null) customCategoriesListener.remove(); 
        if (savingsGoalsListener != null) savingsGoalsListener.remove();
    }

    private class CategoryAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private List<Category> list; private CategoryClickListener listener;
        private int selectedPos = -1; private String selectedName = "";
        CategoryAdapter(List<Category> list, CategoryClickListener listener) { this.list = list; this.listener = listener; }
        public void setItems(List<Category> newList, String selName) {
            this.list = newList; this.selectedName = selName; this.selectedPos = -1;
            for (int i = 0; i < list.size(); i++) if (list.get(i).getName().equals(selectedName)) { selectedPos = i; break; }
            notifyDataSetChanged();
        }
        @Override public int getItemViewType(int p) { return p == list.size() ? 1 : 0; }
        @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int vt) {
            if (vt == 1) return new AddViewHolder(LayoutInflater.from(p.getContext()).inflate(R.layout.item_add_category, p, false));
            return new ItemViewHolder(LayoutInflater.from(p.getContext()).inflate(R.layout.item_category_grid, p, false));
        }
        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int pos) {
            if (holder instanceof ItemViewHolder) {
                ItemViewHolder h = (ItemViewHolder) holder; Category cat = list.get(pos);
                h.tvName.setText(cat.getName()); h.tvEmoji.setText(cat.getEmoji());
                boolean isSel = selectedPos == pos;
                h.card.setStrokeColor(isSel ? getColor(R.color.primary_light) : 0);
                h.card.setStrokeWidth(isSel ? 10 : 0);
                h.itemView.setOnClickListener(v -> {
                    int old = selectedPos; selectedPos = h.getBindingAdapterPosition();
                    if (selectedPos != RecyclerView.NO_POSITION) {
                        selectedName = list.get(selectedPos).getName();
                        if (old != -1) notifyItemChanged(old);
                        notifyItemChanged(selectedPos); listener.onCategoryClick(cat);
                    }
                });
            } else holder.itemView.setOnClickListener(v -> showAddCategoryDialog());
        }
        @Override public int getItemCount() { return list.size() + 1; }

        class ItemViewHolder extends RecyclerView.ViewHolder {
            TextView tvEmoji, tvName; MaterialCardView card;
            ItemViewHolder(View v) { super(v); tvEmoji = v.findViewById(R.id.tvEmoji); tvName = v.findViewById(R.id.tvName); card = v.findViewById(R.id.cardCategory); }
        }
        class AddViewHolder extends RecyclerView.ViewHolder { AddViewHolder(View v) { super(v); } }
    }
    private interface CategoryClickListener { void onCategoryClick(Category cat); }

    private class DateAdapter extends RecyclerView.Adapter<DateAdapter.ViewHolder> {
        private List<Long> list; private DateClickListener listener; private final int selectedPos = 2;
        private final SimpleDateFormat dfDay = new SimpleDateFormat("EEE", Locale.getDefault());
        private final SimpleDateFormat dfDate = new SimpleDateFormat("d", Locale.getDefault());
        public DateAdapter(List<Long> list, DateClickListener listener) { this.list = list; this.listener = listener; }
        @NonNull @Override public ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int vt) {
            return new ViewHolder(LayoutInflater.from(p.getContext()).inflate(R.layout.item_date_strip, p, false));
        }
        @Override public void onBindViewHolder(@NonNull ViewHolder h, int pos) {
            long t = list.get(pos); h.tvDay.setText(dfDay.format(new Date(t))); h.tvDate.setText(dfDate.format(new Date(t)));
            h.card.setCardBackgroundColor(selectedPos == pos ? getColor(R.color.primary_light) : getColor(R.color.surface_light));
            h.itemView.setOnClickListener(v -> listener.onDateClick(t));
        }
        @Override public int getItemCount() { return list.size(); }
        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvDay, tvDate; MaterialCardView card;
            ViewHolder(View v) { super(v); tvDay = v.findViewById(R.id.tvDay); tvDate = v.findViewById(R.id.tvDate); card = v.findViewById(R.id.cardDate); }
        }
    }
    private interface DateClickListener { void onDateClick(long timestamp); }
}