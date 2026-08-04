package com.example.budgettracker;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.List;
import java.util.Locale;

public class DebtAdapter extends RecyclerView.Adapter<DebtAdapter.ViewHolder> {

    private final List<Expense> debts;

    public DebtAdapter(List<Expense> debts) {
        this.debts = debts;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_debt, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Expense debt = debts.get(position);

        holder.tvDebtCategory.setText(debt.category);
        
        // Show remaining balance as the primary amount
        double remaining = debt.amount - debt.totalPaid;
        holder.tvDebtTotal.setText(String.format(Locale.getDefault(), "₱%.2f", remaining));
        
        // FIXED Monthly Calculation: Original Principal / Original Terms
        double monthly = (debt.amount / debt.durationMonths) * (1 + (debt.interestRate / 100));
        holder.tvDebtMonthly.setText(String.format(Locale.getDefault(), "₱%.2f/mo", monthly));
        
        holder.tvDebtDueDate.setText("Every " + debt.dueDate + (debt.dueDate == 1 ? "st" : debt.dueDate == 2 ? "nd" : debt.dueDate == 3 ? "rd" : "th"));
        holder.tvDebtTerms.setText("Term: " + debt.durationMonths + " months");

        // Progress Calculation (based on months)
        int progress = (int) (((double) debt.monthsPaid / debt.durationMonths) * 100);
        holder.progressDebt.setProgress(Math.min(progress, 100));
        
        holder.tvDebtMonthRatio.setText(String.format(Locale.getDefault(), "%d / %d Months Paid", debt.monthsPaid, debt.durationMonths));
        holder.tvDebtProgressLabel.setText(String.format(Locale.getDefault(), "₱%.2f Remaining", remaining));

        // CONTEXTUAL ROUTING: Open Debt Details on card click
        holder.itemView.setOnClickListener(v -> {
            android.content.Context context = v.getContext();
            android.content.Intent intent = new android.content.Intent(context, DebtDetailsActivity.class);
            intent.putExtra("debtId", debt.id);
            intent.putExtra("category", debt.category);
            intent.putExtra("originalAmount", debt.amount);
            intent.putExtra("interestRate", debt.interestRate);
            intent.putExtra("totalPaid", debt.totalPaid);
            intent.putExtra("durationMonths", debt.durationMonths);
            intent.putExtra("dueDate", debt.dueDate);
            intent.putExtra("monthsPaid", debt.monthsPaid);
            context.startActivity(intent);
        });
    }

    @Override
    public int getItemCount() {
        return debts.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDebtCategory, tvDebtTotal, tvDebtMonthly, tvDebtDueDate, tvDebtTerms, tvDebtProgressLabel, tvDebtMonthRatio;
        LinearProgressIndicator progressDebt;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDebtCategory = itemView.findViewById(R.id.tvDebtCategory);
            tvDebtTotal = itemView.findViewById(R.id.tvDebtTotal);
            tvDebtMonthly = itemView.findViewById(R.id.tvDebtMonthly);
            tvDebtDueDate = itemView.findViewById(R.id.tvDebtDueDate);
            tvDebtTerms = itemView.findViewById(R.id.tvDebtTerms);
            tvDebtProgressLabel = itemView.findViewById(R.id.tvDebtProgressLabel);
            tvDebtMonthRatio = itemView.findViewById(R.id.tvDebtMonthRatio);
            progressDebt = itemView.findViewById(R.id.progressDebt);
        }
    }
}