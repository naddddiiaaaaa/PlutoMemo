
package com.example.plutomemo.budget;

public class Transaction {

    private String type;
    private double amount;
    private String category;
    private String description;
    private String date;

    public Transaction(String type, double amount,
                       String category, String description,
                       String date) {

        this.type = type;
        this.amount = amount;
        this.category = category;
        this.description = description;
        this.date = date;
    }

    public String getType() {
        return type;
    }

    public double getAmount() {
        return amount;
    }

    public String getCategory() {
        return category;
    }

    public String getDescription() {
        return description;
    }

    public String getDate() {
        return date;
    }
}
