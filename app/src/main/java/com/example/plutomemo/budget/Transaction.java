package com.example.plutomemo.budget;

import com.google.firebase.firestore.Exclude;

public class Transaction {

    private String type;
    private double amount;
    private String category;
    private String description;
    private String date;

    // Firestore document ID; not stored as a document field.
    private String documentId;

    // Required by Firestore
    public Transaction() {
    }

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

    public void setType(String type) {
        this.type = type;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    @Exclude
    public String getDocumentId() {
        return documentId;
    }

    public void setDocumentId(String documentId) {
        this.documentId = documentId;
    }
}