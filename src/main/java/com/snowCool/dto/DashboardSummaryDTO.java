// src/main/java/com/snowCool/dto/DashboardSummary.java
package com.snowCool.dto;

import java.util.List;

public class DashboardSummaryDTO {
    private final long totalCustomers;
    private final long totalDeliveredChallans;
    private final long totalReceivedChallans;
    private final List<ProductSalesSummary> productSummaries;

    public DashboardSummaryDTO(long totalCustomers,
                            long totalDeliveredChallans,
                            long totalReceivedChallans,
                            List<ProductSalesSummary> productSummaries) {
        this.totalCustomers = totalCustomers;
        this.totalDeliveredChallans = totalDeliveredChallans;
        this.totalReceivedChallans = totalReceivedChallans;
        this.productSummaries = productSummaries;
    }

    // Getters
    public long getTotalCustomers() { return totalCustomers; }
    public long getTotalDeliveredChallans() { return totalDeliveredChallans; }
    public long getTotalReceivedChallans() { return totalReceivedChallans; }
    public List<ProductSalesSummary> getProductSummaries() { return productSummaries; }
}