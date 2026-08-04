package com.example.budgettracker;

import android.graphics.Color;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.ViewHolder> {

    private final List<Expense> transactions;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("MMM dd, yyyy | hh:mm a", Locale.getDefault());
    private static final Map<String, String> emojiCache = new HashMap<>();

    public TransactionAdapter(List<Expense> transactions) {
        this.transactions = transactions;
        initializeEmojiCache();
    }

    private void initializeEmojiCache() {
        if (!emojiCache.isEmpty()) return;
        // Default categories
        emojiCache.put("Gas", "⛽"); emojiCache.put("Wants", "🎁"); 
        emojiCache.put("Family Support", "🏠"); emojiCache.put("Tubig / Bills", "📑"); 
        emojiCache.put("Food & Drinks", "🍔"); emojiCache.put("Allowance", "💰"); 
        emojiCache.put("Salary", "🏢"); emojiCache.put("Business", "📈");
        emojiCache.put("Cash Gift", "🧧"); emojiCache.put("Personal Loan", "🏦"); 
        emojiCache.put("Credit Card", "💳"); emojiCache.put("SPayLater (Shopee)", "🛍️");
    }

    private String getEmojiForCategory(String category, String type) {
        if (category == null) return "🧾";
        if (emojiCache.containsKey(category)) return emojiCache.get(category);
        
        // Dynamic fallback based on type
        if ("Debt".equals(type) || "Debt Payment".equals(type)) return "💳";
        if ("Income".equals(type)) return "💰";
        return "🧾"; // Standard fallback
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_transaction, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Expense transaction = transactions.get(position);

        holder.tvCategory.setText(transaction.category);
        
        // ICONOGRAPHY: Rich Emojis with fallback
        String type = transaction.type != null ? transaction.type : "Expense";
        holder.tvIconText.setText(getEmojiForCategory(transaction.category, type));
        
        if (transaction.note != null && !transaction.note.trim().isEmpty()) {
            holder.tvNote.setVisibility(View.VISIBLE);
            holder.tvNote.setText(transaction.note);
        } else {
            holder.tvNote.setVisibility(View.GONE);
        }

        holder.tvDate.setText(dateFormat.format(new Date(transaction.timestamp)));
        holder.tvTypeTag.setText(type.toUpperCase());
        
        // Apply Semantic Theming
        int incomeColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.income_green);
        int expenseColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.expense_red);
        int savingsColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.savings_blue);
        int debtColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.debt_orange);

        switch (type) {
            case "Income":
                holder.tvAmount.setText(String.format(Locale.getDefault(), "+₱%.2f", transaction.amount));
                holder.tvAmount.setTextColor(incomeColor);
                holder.tvTypeTag.setBackgroundTintList(android.content.res.ColorStateList.valueOf(incomeColor));
                break;
            case "Debt":
                holder.tvAmount.setText(String.format(Locale.getDefault(), "₱%.2f", transaction.amount));
                holder.tvAmount.setTextColor(debtColor);
                holder.tvTypeTag.setBackgroundTintList(android.content.res.ColorStateList.valueOf(debtColor));
                break;
            case "Savings":
                holder.tvAmount.setText(String.format(Locale.getDefault(), "-₱%.2f", transaction.amount));
                holder.tvAmount.setTextColor(savingsColor);
                holder.tvTypeTag.setBackgroundTintList(android.content.res.ColorStateList.valueOf(savingsColor));
                break;
            case "Debt Payment":
                holder.tvAmount.setText(String.format(Locale.getDefault(), "-₱%.2f", transaction.amount));
                holder.tvAmount.setTextColor(expenseColor);
                holder.tvTypeTag.setBackgroundTintList(android.content.res.ColorStateList.valueOf(expenseColor));
                break;
            default: // Expense
                holder.tvAmount.setText(String.format(Locale.getDefault(), "-₱%.2f", transaction.amount));
                holder.tvAmount.setTextColor(expenseColor);
                holder.tvTypeTag.setBackgroundTintList(android.content.res.ColorStateList.valueOf(expenseColor));
                break;
        }
    }

    @Override
    public int getItemCount() {
        return transactions.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvCategory, tvNote, tvDate, tvAmount, tvIconText, tvTypeTag;
        MaterialCardView cardIcon;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCategory = itemView.findViewById(R.id.tvCategory);
            tvNote = itemView.findViewById(R.id.tvNote);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvAmount = itemView.findViewById(R.id.tvAmount);
            tvIconText = itemView.findViewById(R.id.tvIconText);
            tvTypeTag = itemView.findViewById(R.id.tvTypeTag);
            cardIcon = itemView.findViewById(R.id.cardIcon);
        }
    }
}