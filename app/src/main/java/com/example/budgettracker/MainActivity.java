package com.example.budgettracker;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;

public class MainActivity extends AppCompatActivity {

    private BottomNavigationView bottomNavigationView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Initialize Theme from Preferences
        SharedPreferences prefs = getSharedPreferences("AppPrefs", MODE_PRIVATE);
        int themeMode = prefs.getInt("themeMode", 0);
        applyTheme(themeMode);

        super.onCreate(savedInstanceState);
        
        // CRITICAL: Full Edge-to-Edge Rendering
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        
        setContentView(R.layout.activity_main);

        Toolbar topToolbar = findViewById(R.id.topToolbar);
        FloatingActionButton fabGlobalAdd = findViewById(R.id.fabGlobalAdd);
        bottomNavigationView = findViewById(R.id.bottomNavigationView);

        // MANUAL INSET HANDLING
        final View appBarLayout = findViewById(R.id.appBarLayout);
        final View bottomAppBar = findViewById(R.id.bottomAppBar);
        
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main_coordinator), (v, windowInsets) -> {
            Insets systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            if (appBarLayout != null) appBarLayout.setPadding(0, systemBars.top, 0, 0);
            if (bottomAppBar != null) bottomAppBar.setPadding(0, 0, 0, systemBars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        setupNavigation();
        setupBackStackListener();

        topToolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.nav_settings) {
                Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
                startActivity(intent);
                return true;
            }
            return false;
        });

        if (savedInstanceState == null) {
            // Initial load: Home screen
            loadFragment(new HomeFragment(), false);
            bottomNavigationView.getMenu().findItem(R.id.nav_home).setChecked(true);
        }

        fabGlobalAdd.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, AddTransactionActivity.class));
        });
    }

    private void setupNavigation() {
        bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            
            // NAVIGATION STATE SYNC: Manual reset to avoid double-highlighting
            clearMenuSelection();
            item.setChecked(true);
            
            if (itemId == R.id.nav_home) {
                loadFragment(new HomeFragment(), true);
                return true;
            } else if (itemId == R.id.nav_transactions) {
                loadFragment(new TransactionsFragment(), true);
                return true;
            } else if (itemId == R.id.nav_debts) {
                loadFragment(new DebtsFragment(), true);
                return true;
            } else if (itemId == R.id.nav_reports) {
                loadFragment(new ReportsFragment(), true);
                return true;
            }
            return false;
        });
    }

    private void setupBackStackListener() {
        getSupportFragmentManager().addOnBackStackChangedListener(() -> {
            Fragment currentFragment = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
            clearMenuSelection();

            if (currentFragment instanceof HomeFragment) {
                bottomNavigationView.getMenu().findItem(R.id.nav_home).setChecked(true);
            } else if (currentFragment instanceof TransactionsFragment) {
                bottomNavigationView.getMenu().findItem(R.id.nav_transactions).setChecked(true);
            } else if (currentFragment instanceof DebtsFragment) {
                bottomNavigationView.getMenu().findItem(R.id.nav_debts).setChecked(true);
            } else if (currentFragment instanceof ReportsFragment) {
                bottomNavigationView.getMenu().findItem(R.id.nav_reports).setChecked(true);
            }
        });
    }

    private void clearMenuSelection() {
        int menuSize = bottomNavigationView.getMenu().size();
        for (int i = 0; i < menuSize; i++) {
            bottomNavigationView.getMenu().getItem(i).setChecked(false);
        }
    }

    private void applyTheme(int mode) {
        switch (mode) {
            case 1: AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO); break;
            case 2: AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES); break;
            default: AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM); break;
        }
    }

    private void loadFragment(Fragment fragment, boolean addToBackstack) {
        androidx.fragment.app.FragmentTransaction transaction = getSupportFragmentManager().beginTransaction();
        transaction.replace(R.id.fragment_container, fragment);
        if (addToBackstack) {
            transaction.addToBackStack(null);
        }
        transaction.commit();
    }
}