package com.example.budgettracker;

public class Expense {
    public String id;
    public String type;
    public String category;
    public double amount;
    public long timestamp;
    public String note;
    
    public int durationMonths;
    public int dueDate; 
    public double interestRate; 
    public int monthsPaid; // For tracking debt progress

    @com.google.firebase.firestore.Exclude
    public double totalPaid; // Locally calculated, not stored in Firestore record directly

    public Expense() {}

    public Expense(String type, String category, double amount, long timestamp, String note, int durationMonths, int dueDate, double interestRate) {
        this.type = type;
        this.category = category;
        this.amount = amount;
        this.timestamp = timestamp;
        this.note = note;
        this.durationMonths = durationMonths;
        this.dueDate = dueDate;
        this.interestRate = interestRate;
        this.monthsPaid = 0;
    }

    public double getAmount() {
        return amount;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("[" + type + "] " + category);
        if (note != null && !note.trim().isEmpty()) {
            sb.append(" (").append(note).append(")");
        }
        sb.append("\n₱").append(String.format("%.2f", amount));
        
        if (durationMonths > 0) {
            double expectedMonthly = (amount / durationMonths) * (1 + (interestRate / 100));
            sb.append("\n[Term: ").append(durationMonths).append(" mos | Due: ").append(dueDate).append("th | Int: ").append(interestRate).append("%]");
            sb.append("\nMonths Paid: ").append(monthsPaid).append("/").append(durationMonths);
            sb.append("\nEstimated Monthly: ₱").append(String.format("%.2f", expectedMonthly));
        }
        return sb.toString();
    }
}