package com.example.budgettracker;

import com.google.firebase.Timestamp;

public class SavingsGoal {
    private String id;
    private String goalName;
    private double currentAmount;
    private double targetAmount;
    private String userId;
    private Timestamp createdAt;
    private boolean isTargetless;

    public SavingsGoal() {
        // Required for Firestore serialization
    }

    public SavingsGoal(String id, String goalName, double currentAmount, double targetAmount, String userId, Timestamp createdAt, boolean isTargetless) {
        this.id = id;
        this.goalName = goalName;
        this.currentAmount = currentAmount;
        this.targetAmount = targetAmount;
        this.userId = userId;
        this.createdAt = createdAt;
        this.isTargetless = isTargetless;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getGoalName() {
        return goalName;
    }

    public void setGoalName(String goalName) {
        this.goalName = goalName;
    }

    public double getCurrentAmount() {
        return currentAmount;
    }

    public void setCurrentAmount(double currentAmount) {
        this.currentAmount = currentAmount;
    }

    public double getTargetAmount() {
        return targetAmount;
    }

    public void setTargetAmount(double targetAmount) {
        this.targetAmount = targetAmount;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isTargetless() {
        return isTargetless;
    }

    public void setTargetless(boolean targetless) {
        isTargetless = targetless;
    }
}