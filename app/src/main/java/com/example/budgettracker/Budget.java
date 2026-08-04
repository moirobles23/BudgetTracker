package com.example.budgettracker;

public class Budget {
    public String category;
    public double targetAmount;

    public Budget() {}

    public Budget(String category, double targetAmount) {
        this.category = category;
        this.targetAmount = targetAmount;
    }
}