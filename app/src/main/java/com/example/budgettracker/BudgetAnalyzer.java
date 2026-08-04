package com.example.budgettracker;

public class BudgetAnalyzer {
    private double currentBalance = 0;
    private double remainingDebt = 0;

    /**
     * Updates the base finances using direct database values.
     * @param balance The user's actual global base balance from Firestore.
     * @param totalRemainingDebt The sum of all unpaid debt principals.
     */
    public void updateBaseFinances(double balance, double totalRemainingDebt) {
        this.currentBalance = balance;
        this.remainingDebt = totalRemainingDebt;
    }

    /**
     * Calculates Safe-to-Spend.
     * Formula: Wallet Balance - Total Remaining Debt.
     * If debt exceeds balance, returns 0 (Deficit).
     */
    public double getSafeToSpend() {
        double safeAmount = currentBalance - remainingDebt;
        return Math.max(0, safeAmount);
    }

    public String getStatusWarning() {
        double safeAmount = getSafeToSpend();
        if (currentBalance < remainingDebt) {
            return "CRITICAL WARNING: Total debt exceeds your current balance. Halt all spending.";
        } else if (remainingDebt > (currentBalance * 0.5)) {
            return "WARNING: Debt is more than 50% of your balance. Focus on repayment.";
        } else if (safeAmount < (currentBalance * 0.1) && currentBalance > 0) {
            return "WARNING: Safe-to-spend buffer is very low.";
        } else {
            return "STATUS: Healthy Balance. Spending is within safe parameters.";
        }
    }

    public String simulatePurchase(double itemCost) {
        double safeToSpend = getSafeToSpend();
        double predictedSafe = safeToSpend - itemCost;
        
        if (itemCost > safeToSpend) {
            return "NOT RECOMMENDED: This exceeds your Safe-to-Spend limit of " + String.format("₱%.2f", safeToSpend);
        } else if (predictedSafe < (currentBalance * 0.15)) {
            return "RISKY: This leaves a dangerously small buffer of " + String.format("₱%.2f", predictedSafe);
        } else {
            return "OKAY: You will safely have " + String.format("₱%.2f", predictedSafe) + " remaining.";
        }
    }
}