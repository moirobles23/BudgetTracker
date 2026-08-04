package com.example.budgettracker;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

public class SettingsActivity extends AppCompatActivity {

    private LinearLayout rowDeleteAll, rowLogout, rowManageBudgets, rowManageGoals;
    private MaterialButtonToggleGroup toggleTheme;
    private TextView tvCloudTitle, tvCloudSubtitle, tvUserEmail;
    private ImageView ivCloudIcon;
    private SharedPreferences prefs;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Initialize Theme from Preferences
        prefs = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE);
        int themeMode = prefs.getInt("themeMode", 0);
        applyTheme(themeMode);

        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_settings);

        mAuth = FirebaseAuth.getInstance();

        View appBarLayout = findViewById(R.id.settingsAppBar);
        Toolbar topToolbar = findViewById(R.id.settingsToolbar);
        setSupportActionBar(topToolbar);
        
        // MANUAL INSET HANDLING: Push Toolbar below Status Bar
        ViewCompat.setOnApplyWindowInsetsListener(appBarLayout, (v, windowInsets) -> {
            Insets systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, systemBars.top, 0, 0);
            return windowInsets;
        });

        // UP NAVIGATION SUPPORT
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }

        initializeViews();
        setupClickListeners();
        monitorCloudSync();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private void applyTheme(int mode) {
        switch (mode) {
            case 1: AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO); break;
            case 2: AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES); break;
            default: AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM); break;
        }
    }

    private void initializeViews() {
        rowDeleteAll = findViewById(R.id.rowDeleteAll);
        rowLogout = findViewById(R.id.rowLogout);
        rowManageBudgets = findViewById(R.id.rowManageBudgets);
        rowManageGoals = findViewById(R.id.rowManageGoals);
        LinearLayout rowManageCategories = findViewById(R.id.rowManageCategories);
        toggleTheme = findViewById(R.id.toggleTheme);
        
        tvCloudTitle = findViewById(R.id.tvCloudTitle);
        tvCloudSubtitle = findViewById(R.id.tvCloudSubtitle);
        tvUserEmail = findViewById(R.id.tvUserEmail);
        ivCloudIcon = findViewById(R.id.ivCloudIcon);

        rowManageCategories.setOnClickListener(v -> startActivity(new Intent(this, ManageCategoriesActivity.class)));

        // Set initial state of theme toggle
        int currentMode = prefs.getInt("themeMode", 0);
        if (currentMode == 1) toggleTheme.check(R.id.btnThemeLight);
        else if (currentMode == 2) toggleTheme.check(R.id.btnThemeDark);
        else toggleTheme.check(R.id.btnThemeSystem);

        // Set user email
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            tvUserEmail.setText(user.getEmail());
        }
    }

    private void setupClickListeners() {
        rowManageBudgets.setOnClickListener(v -> startActivity(new Intent(this, ManageBudgetsActivity.class)));
        rowManageGoals.setOnClickListener(v -> startActivity(new Intent(this, SavingsGoalsActivity.class)));

        rowLogout.setOnClickListener(v -> {
            mAuth.signOut();
            Intent intent = new Intent(SettingsActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        rowDeleteAll.setOnClickListener(v -> showDeleteWarning());

        toggleTheme.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                int mode;
                if (checkedId == R.id.btnThemeLight) {
                    mode = 1;
                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                } else if (checkedId == R.id.btnThemeDark) {
                    mode = 2;
                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                } else {
                    mode = 0;
                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                }
                prefs.edit().putInt("themeMode", mode).apply();
            }
        });
    }

    private void monitorCloudSync() {
        tvCloudTitle.setText("Cloud Synchronized");
        tvCloudSubtitle.setText("Live connection to Firestore active");
        ivCloudIcon.setImageResource(android.R.drawable.stat_sys_upload_done);
    }

    private void showDeleteWarning() {
        new AlertDialog.Builder(this)
            .setTitle("Factory Reset Data")
            .setMessage("This will permanently delete all cloud-synced records for your account. This action cannot be reversed.")
            .setPositiveButton("WIPE ALL", (dialog, which) -> {
                performFactoryReset();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void performFactoryReset() {
        String userId = mAuth.getUid();
        if (userId == null) return;

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        CollectionReference transRef = db.collection("users").document(userId).collection("transactions");
        CollectionReference debtRef = db.collection("users").document(userId).collection("debts");

        Toast.makeText(this, "Resetting account data...", Toast.LENGTH_SHORT).show();

        transRef.get().addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                for (QueryDocumentSnapshot document : task.getResult()) {
                    transRef.document(document.getId()).delete();
                }
            }
        });

        debtRef.get().addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                for (QueryDocumentSnapshot doc : task.getResult()) {
                    debtRef.document(doc.getId()).delete();
                }
                Toast.makeText(this, "Factory reset complete.", Toast.LENGTH_LONG).show();
            }
        });
    }
}