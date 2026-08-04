package com.example.budgettracker;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.List;

public class SavingsGoalAdapter extends RecyclerView.Adapter<SavingsGoalAdapter.ViewHolder> {

    private final List<SavingsGoal> goals;
    private final OnGoalInteractionListener listener;

    public interface OnGoalInteractionListener {
        void onEditClick(SavingsGoal goal);
        void onDeleteClick(SavingsGoal goal);
    }

    public SavingsGoalAdapter(List<SavingsGoal> goals, OnGoalInteractionListener listener) {
        this.goals = goals;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_savings_goal, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        SavingsGoal goal = goals.get(position);

        holder.tvGoalName.setText(goal.getGoalName());
        
        // MATHEMATICAL CRASH PREVENTION: Check for Open Savings (target == 0 or null)
        if (goal.isTargetless() || goal.getTargetAmount() <= 0) {
            // "Open Savings" mode
            holder.tvProgressLabel.setText(String.format("%s Saved", CurrencyUtils.formatCurrency(goal.getCurrentAmount())));
            holder.progressIndicator.setVisibility(View.GONE);
            holder.tvGoalBadge.setVisibility(View.VISIBLE);
        } else {
            // "Target Goal" mode
            String combinedAmount = CurrencyUtils.formatCurrency(goal.getCurrentAmount()) + 
                                   " / " + CurrencyUtils.formatCurrency(goal.getTargetAmount());
            holder.tvProgressLabel.setText(combinedAmount);
            
            holder.progressIndicator.setVisibility(View.VISIBLE);
            holder.tvGoalBadge.setVisibility(View.GONE);

            // Safe progress calculation
            int progress = (int) ((goal.getCurrentAmount() / goal.getTargetAmount()) * 100);
            holder.progressIndicator.setProgress(Math.min(Math.max(0, progress), 100));
        }

        holder.btnGoalMenu.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(v.getContext(), v);
            popup.getMenu().add("Edit Goal");
            popup.getMenu().add("Delete Goal");
            popup.setOnMenuItemClickListener(item -> {
                CharSequence title = item.getTitle();
                if (title != null) {
                    if ("Edit Goal".contentEquals(title)) {
                        listener.onEditClick(goal);
                    } else if ("Delete Goal".contentEquals(title)) {
                        listener.onDeleteClick(goal);
                    }
                }
                return true;
            });
            popup.show();
        });
    }

    @Override
    public int getItemCount() {
        return goals.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvGoalName, tvProgressLabel, tvGoalBadge;
        LinearProgressIndicator progressIndicator;
        ImageButton btnGoalMenu;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvGoalName = itemView.findViewById(R.id.tvGoalName);
            tvProgressLabel = itemView.findViewById(R.id.tvProgressLabel);
            tvGoalBadge = itemView.findViewById(R.id.tvGoalBadge);
            progressIndicator = itemView.findViewById(R.id.progressIndicator);
            btnGoalMenu = itemView.findViewById(R.id.btnGoalMenu);
        }
    }
}