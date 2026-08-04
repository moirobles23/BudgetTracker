package com.example.budgettracker;

import com.google.firebase.firestore.Exclude;

public class Category {
    private String id;
    private String name;
    private String emoji;
    private String transactionType;
    private boolean isDefault;

    public Category() {}

    public Category(String id, String name, String emoji, String transactionType, boolean isDefault) {
        this.id = id;
        this.name = name;
        this.emoji = emoji;
        this.transactionType = transactionType;
        this.isDefault = isDefault;
    }

    // Helper for creating hardcoded defaults
    public Category(String name, String emoji) {
        this.name = name;
        this.emoji = emoji;
        this.isDefault = true;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmoji() { return emoji; }
    public void setEmoji(String emoji) { this.emoji = emoji; }
    public String getTransactionType() { return transactionType; }
    public void setTransactionType(String transactionType) { this.transactionType = transactionType; }
    public boolean isDefault() { return isDefault; }
    public void setDefault(boolean aDefault) { isDefault = aDefault; }

    @Exclude
    public int getIconRes() { return 0; } // Compatibility stub for old references
}