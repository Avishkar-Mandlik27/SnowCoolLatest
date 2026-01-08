// src/main/java/com/snowCool/dto/ProductStockSummary.java
package com.snowCool.dto;

public class ProductSalesSummary {
    private final String productName;
    private final long totalDelivered;
    private final long totalReceived;

    public ProductSalesSummary(String productName, long totalDelivered, long totalReceived) {
        this.productName = productName;
        this.totalDelivered = totalDelivered;
        this.totalReceived = totalReceived;
    }

    // Getters
    public String getProductName() {
        return productName;
    }

    public long getTotalDelivered() {
        return totalDelivered;
    }

    public long getTotalReceived() {
        return totalReceived;
    }

    // Optional: toString for debugging
    @Override
    public String toString() {
        return "ProductSalesSummary{" +
                "productName='" + productName + '\'' +
                ", totalDelivered=" + totalDelivered +
                ", totalReceived=" + totalReceived +
                '}';
    }
}