package com.example.budgettracker;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ManageCategoriesActivity extends AppCompatActivity implements CategoryManagementAdapter.OnCategoryActionListener {

    private TabLayout tabLayout;
    private RecyclerView rvCategories;
    private CategoryManagementAdapter adapter;
    private List<Category> displayedCategories;
    private String currentType = "Expense";

    private CollectionReference categoriesRef;
    private ListenerRegistration syncListener;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        SharedPreferences prefs = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE);
        int themeMode = prefs.getInt("themeMode", 0);
        applyTheme(themeMode);

        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_manage_categories);

        View appBarLayout = findViewById(R.id.appBarLayout);
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        ViewCompat.setOnApplyWindowInsetsListener(appBarLayout, (v, windowInsets) -> {
            Insets systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, systemBars.top, 0, 0);
            return windowInsets;
        });

        tabLayout = findViewById(R.id.tabLayout);
        rvCategories = findViewById(R.id.rvCategories);
        ExtendedFloatingActionButton fabAdd = findViewById(R.id.fabAddCategory);

        displayedCategories = new ArrayList<>();
        adapter = new CategoryManagementAdapter(displayedCategories, this);
        rvCategories.setLayoutManager(new LinearLayoutManager(this));
        rvCategories.setAdapter(adapter);

        String uId = FirebaseAuth.getInstance().getUid();
        if (uId != null) {
            categoriesRef = FirebaseFirestore.getInstance().collection("users").document(uId).collection("custom_categories");
            setupRealTimeSync();
        }

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                currentType = tab.getText().toString();
                refreshList();
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });

        fabAdd.setOnClickListener(v -> showCategoryDialog(null));
    }

    private void applyTheme(int mode) {
        switch (mode) {
            case 1: AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO); break;
            case 2: AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES); break;
            default: AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM); break;
        }
    }

    private List<Category> allCustomCategories = new ArrayList<>();

    private void setupRealTimeSync() {
        syncListener = categoriesRef.addSnapshotListener((value, error) -> {
            if (error != null) return;
            allCustomCategories.clear();
            if (value != null) {
                for (QueryDocumentSnapshot doc : value) {
                    Category cat = doc.toObject(Category.class);
                    cat.setId(doc.getId());
                    cat.setDefault(false);
                    allCustomCategories.add(cat);
                }
            }
            refreshList();
        });
    }

    private void refreshList() {
        displayedCategories.clear();
        
        // 1. Add Defaults
        String[] defaults;
        switch (currentType) {
            case "Income": defaults = Constants.CAT_INCOME; break;
            case "Debt": defaults = Constants.CAT_DEBT; break;
            default: defaults = Constants.CAT_EXPENSES; break;
        }
        
        Map<String, String> emojiMap = getEmojiMap();
        for (String s : defaults) {
            displayedCategories.add(new Category(s, emojiMap.getOrDefault(s, "❓")));
        }

        // 2. Add Custom
        for (Category cat : allCustomCategories) {
            if (currentType.equals(cat.getTransactionType())) {
                displayedCategories.add(cat);
            }
        }

        adapter.notifyDataSetChanged();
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

    private void showCategoryDialog(@Nullable Category existing) {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_add_category, null);
        TextInputLayout tlName = v.findViewById(R.id.tlCategoryName);
        TextInputLayout tlEmoji = v.findViewById(R.id.tlCategoryEmoji);
        tlEmoji.getEditText().setFilters(new InputFilter[]{new InputFilter.LengthFilter(2)});

        String title = existing == null ? "New " + currentType + " Category" : "Edit Category";
        if (existing != null) {
            tlName.getEditText().setText(existing.getName());
            tlEmoji.getEditText().setText(existing.getEmoji());
        }

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(v)
                .setPositiveButton(existing == null ? "Add" : "Update", (d, w) -> {
                    String name = tlName.getEditText().getText().toString().trim();
                    String emoji = tlEmoji.getEditText().getText().toString().trim();
                    if (!name.isEmpty() && !emoji.isEmpty()) {
                        saveCategory(existing, name, emoji);
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void saveCategory(@Nullable Category existing, String name, String emoji) {
        if (categoriesRef == null) return;
        
        Map<String, Object> data = new HashMap<>();
        data.put("name", name);
        data.put("emoji", emoji);
        data.put("transactionType", currentType);
        data.put("isDefault", false);

        if (existing == null) {
            categoriesRef.add(data);
        } else {
            categoriesRef.document(existing.getId()).set(data);
        }
    }

    @Override
    public void onEdit(Category category) {
        showCategoryDialog(category);
    }

    @Override
    public void onDelete(Category category) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Category")
                .setMessage("Are you sure you want to delete '" + category.getName() + "'?")
                .setPositiveButton("Delete", (d, w) -> {
                    if (categoriesRef != null) categoriesRef.document(category.getId()).delete();
                })
                .setNegativeButton("Cancel", null).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (syncListener != null) syncListener.remove();
    }
}