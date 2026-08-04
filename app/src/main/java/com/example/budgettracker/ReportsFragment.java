package com.example.budgettracker;

import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.utils.ColorTemplate;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class ReportsFragment extends Fragment {

    private AutoCompleteTextView actvTimeFilter;
    private TextView tvTotalIncome, tvTotalExpense;
    private PieChart pieChartCategories;
    private BarChart barChartBudget;

    private CollectionReference transactionsRef, budgetsRef;
    private ListenerRegistration syncListener, budgetListener;
    private Map<String, Double> budgetTargets = new HashMap<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_reports, container, false);

        initializeViews(view);
        
        String userId = FirebaseAuth.getInstance().getUid();
        if (userId != null) {
            transactionsRef = FirebaseFirestore.getInstance().collection("users").document(userId).collection("transactions");
            budgetsRef = FirebaseFirestore.getInstance().collection("users").document(userId).collection("budgets");
            loadBudgets();
        }

        setupTimeFilter();
        if (transactionsRef != null) {
            loadFilteredData("This Month");
        }

        return view;
    }

    private void initializeViews(View view) {
        actvTimeFilter = view.findViewById(R.id.actvTimeFilter);
        tvTotalIncome = view.findViewById(R.id.tvTotalIncome);
        tvTotalExpense = view.findViewById(R.id.tvTotalExpense);
        pieChartCategories = view.findViewById(R.id.pieChartCategories);
        barChartBudget = view.findViewById(R.id.barChartBudget);
    }

    private void setupTimeFilter() {
        String[] filters = {"This Week", "This Month", "This Year"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(getContext(), android.R.layout.simple_dropdown_item_1line, filters);
        actvTimeFilter.setAdapter(adapter);

        actvTimeFilter.setOnItemClickListener((parent, view, position, id) -> loadFilteredData(filters[position]));
    }

    private void loadFilteredData(String filterType) {
        if (syncListener != null) syncListener.remove();

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);

        if (filterType.equals("This Week")) {
            cal.set(Calendar.DAY_OF_WEEK, cal.getFirstDayOfWeek());
        } else if (filterType.equals("This Month")) {
            cal.set(Calendar.DAY_OF_MONTH, 1);
        } else if (filterType.equals("This Year")) {
            cal.set(Calendar.DAY_OF_YEAR, 1);
        }

        long startTimestamp = cal.getTimeInMillis();

        syncListener = transactionsRef.whereGreaterThanOrEqualTo("timestamp", startTimestamp)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Log.w("Firestore", "Listen failed.", error);
                        return;
                    }
                    if (!isAdded()) return;

                    double totalIncome = 0;
                    double totalExpense = 0;
                    HashMap<String, Float> categoryMap = new HashMap<>();

                    if (value != null) {
                        for (QueryDocumentSnapshot doc : value) {
                            Expense exp = doc.toObject(Expense.class);
                            if (exp.type == null) continue;

                            if (exp.type.equals("Income")) {
                                totalIncome += exp.amount;
                            } else if (exp.type.equals("Debt Payment") || exp.type.equals("Expense") || exp.type.equals("Savings")) {
                                totalExpense += exp.amount;
                                Float currentSum = categoryMap.get(exp.category);
                                categoryMap.put(exp.category, (currentSum != null ? currentSum : 0f) + (float) exp.amount);
                            }
                        }
                    }

                    updateUI(totalIncome, totalExpense, categoryMap);
                });
    }

    private void loadBudgets() {
        budgetListener = budgetsRef.addSnapshotListener((value, error) -> {
            if (error != null || value == null || !isAdded()) return;
            budgetsRef.get().addOnSuccessListener(queryDocumentSnapshots -> {
                budgetTargets.clear();
                for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                    Budget b = doc.toObject(Budget.class);
                    budgetTargets.put(b.category, b.targetAmount);
                }
                // Reload data if timeframe was already loaded
                if (actvTimeFilter.getText() != null) {
                    loadFilteredData(actvTimeFilter.getText().toString());
                }
            });
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (syncListener != null) syncListener.remove();
        if (budgetListener != null) budgetListener.remove();
    }

    private void updateUI(double income, double expense, HashMap<String, Float> categoryMap) {
        tvTotalIncome.setText(String.format(Locale.getDefault(), "₱%.2f", income));
        tvTotalExpense.setText(String.format(Locale.getDefault(), "₱%.2f", expense));

        populatePieChart(categoryMap);
        populateBarChart(categoryMap);
    }

    private void populatePieChart(HashMap<String, Float> categoryMap) {
        ArrayList<PieEntry> entries = new ArrayList<>();
        for (Map.Entry<String, Float> entry : categoryMap.entrySet()) {
            entries.add(new PieEntry(entry.getValue(), entry.getKey()));
        }

        PieDataSet dataSet = new PieDataSet(entries, "");
        dataSet.setColors(ColorTemplate.MATERIAL_COLORS);
        dataSet.setSliceSpace(2f);
        
        // FIX: Disable inner slice labels to prevent overlapping
        dataSet.setDrawValues(false); 
        pieChartCategories.setDrawEntryLabels(false);

        PieData data = new PieData(dataSet);
        pieChartCategories.setData(data);
        pieChartCategories.getDescription().setEnabled(false);
        pieChartCategories.setCenterText("Outflows");
        pieChartCategories.setCenterTextSize(16f);
        pieChartCategories.setHoleRadius(60f);
        pieChartCategories.animateY(1000);
        
        Legend l = pieChartCategories.getLegend();
        l.setVerticalAlignment(Legend.LegendVerticalAlignment.BOTTOM);
        l.setHorizontalAlignment(Legend.LegendHorizontalAlignment.CENTER);
        l.setOrientation(Legend.LegendOrientation.HORIZONTAL);
        l.setDrawInside(false);
        l.setTextSize(10f);
        l.setWordWrapEnabled(true);
        l.setForm(Legend.LegendForm.CIRCLE);
        
        pieChartCategories.invalidate();
    }

    private void populateBarChart(HashMap<String, Float> categoryMap) {
        ArrayList<BarEntry> planEntries = new ArrayList<>();
        ArrayList<BarEntry> actualEntries = new ArrayList<>();
        ArrayList<String> categories = new ArrayList<>();

        int i = 0;
        for (Map.Entry<String, Float> entry : categoryMap.entrySet()) {
            if (i >= 5) break; 
            categories.add(entry.getKey());
            actualEntries.add(new BarEntry(i, entry.getValue()));
            
            // Use real budget target or default 0
            float target = budgetTargets.getOrDefault(entry.getKey(), 0.0).floatValue();
            planEntries.add(new BarEntry(i, target)); 
            i++;
        }

        if (categories.isEmpty()) {
            barChartBudget.clear();
            return;
        }

        BarDataSet planSet = new BarDataSet(planEntries, "Target");
        planSet.setColor(Color.parseColor("#BDBDBD"));

        BarDataSet actualSet = new BarDataSet(actualEntries, "Actual");
        actualSet.setColor(Color.parseColor("#B71C1C")); // High Contrast

        BarData data = new BarData(planSet, actualSet);
        data.setBarWidth(0.35f);
        data.setValueTextSize(10f);

        barChartBudget.setData(data);
        barChartBudget.groupBars(-0.5f, 0.2f, 0.05f);

        XAxis xAxis = barChartBudget.getXAxis();
        xAxis.setValueFormatter(new IndexAxisValueFormatter(categories));
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setCenterAxisLabels(true);
        xAxis.setGranularity(1f);
        xAxis.setTextSize(10f);
        
        // FIX: Rotate labels and add bottom offset to prevent clipping
        xAxis.setLabelRotationAngle(45f);
        barChartBudget.setExtraBottomOffset(30f); 

        xAxis.setAxisMinimum(-0.5f);
        xAxis.setAxisMaximum(categories.size() - 0.5f);

        barChartBudget.getDescription().setEnabled(false);
        barChartBudget.getAxisRight().setEnabled(false);
        barChartBudget.animateY(1000);
        barChartBudget.invalidate();
    }
}