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

public class GoalCardAdapter extends RecyclerView.Adapter<GoalCardAdapter.ViewHolder> {

    private final List<SavingsGoal> goals;

    public GoalCardAdapter(List<SavingsGoal> goals) {
        this.goals = goals;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_goal_card, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        SavingsGoal goal = goals.get(position);

        holder.tvGoalName.setText(goal.getGoalName());
        
        // Division-by-Zero Protection
        if (goal.isTargetless() || goal.getTargetAmount() <= 0) {
            holder.tvGoalPercent.setText("Continuous");
            holder.progressGoal.setVisibility(View.GONE);
            holder.tvGoalTarget.setText(CurrencyUtils.formatCurrency(goal.getCurrentAmount()));
        } else {
            int percent = (int) ((goal.getCurrentAmount() / goal.getTargetAmount()) * 100);
            percent = Math.min(Math.max(0, percent), 100);
            
            holder.progressGoal.setVisibility(View.VISIBLE);
            holder.progressGoal.setProgress(percent);
            holder.tvGoalPercent.setText(percent + "%");

            String targetText = "of " + CurrencyUtils.formatCurrency(goal.getTargetAmount());
            holder.tvGoalTarget.setText(targetText);
        }
    }

    @Override
    public int getItemCount() {
        return goals.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvGoalName, tvGoalPercent, tvGoalTarget;
        LinearProgressIndicator progressGoal;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvGoalName = itemView.findViewById(R.id.tvGoalName);
            tvGoalPercent = itemView.findViewById(R.id.tvGoalPercent);
            tvGoalTarget = itemView.findViewById(R.id.tvGoalTarget);
            progressGoal = itemView.findViewById(R.id.progressGoal);
        }
    }
}