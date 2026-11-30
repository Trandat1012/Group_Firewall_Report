package com.gymmanagement.api.payment.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record RevenueReportResponse(
        LocalDate fromDate,
        LocalDate toDate,
        BigDecimal totalRevenue,
        long totalTransactions,
        BigDecimal averageTransaction,
        String bestSellingPackage,
        BigDecimal bestSellingPackageRevenue,
        List<DailyRevenueItem> dailyRevenue,
        List<PackageRevenueItem> packageRevenue) {

    public record DailyRevenueItem(
            LocalDate date,
            String label,
            BigDecimal revenue,
            long transactionCount,
            int percentage) {
    }

    public record PackageRevenueItem(
            UUID packageId,
            String packageName,
            BigDecimal revenue,
            long transactionCount,
            int percentage) {
    }
}
