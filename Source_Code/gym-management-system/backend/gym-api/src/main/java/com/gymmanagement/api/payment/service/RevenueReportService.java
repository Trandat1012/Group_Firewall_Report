package com.gymmanagement.api.payment.service;

import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.membership.entity.SubscriptionStatus;
import com.gymmanagement.api.membership.repository.MemberSubscriptionRepository;
import com.gymmanagement.api.payment.dto.RevenueReportResponse;
import com.gymmanagement.api.payment.dto.RevenueReportResponse.DailyRevenueItem;
import com.gymmanagement.api.payment.dto.RevenueReportResponse.PackageRevenueItem;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RevenueReportService {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final List<SubscriptionStatus> PAID_STATUSES = List.of(
            SubscriptionStatus.ACTIVE, SubscriptionStatus.ON_HOLD, SubscriptionStatus.EXPIRED);

    private final MemberSubscriptionRepository subscriptionRepository;

    public RevenueReportService(MemberSubscriptionRepository subscriptionRepository) {
        this.subscriptionRepository = subscriptionRepository;
    }

    @Transactional(readOnly = true)
    public RevenueReportResponse report(LocalDate fromDate, LocalDate toDate, UUID packageId) {
        validateRange(fromDate, toDate);

        var from = fromDate.atStartOfDay(VIETNAM).toInstant();
        var toExclusive = toDate.plusDays(1).atStartOfDay(VIETNAM).toInstant();
        List<MemberSubscription> subscriptions = packageId == null
                ? subscriptionRepository.findRevenueSubscriptions(from, toExclusive, PAID_STATUSES)
                : subscriptionRepository.findRevenueSubscriptionsByPackage(from, toExclusive, PAID_STATUSES, packageId);

        Map<LocalDate, RevenueBucket> byDate = new LinkedHashMap<>();
        for (LocalDate date = fromDate; !date.isAfter(toDate); date = date.plusDays(1)) {
            byDate.put(date, new RevenueBucket());
        }
        Map<UUID, PackageBucket> byPackage = new LinkedHashMap<>();

        for (MemberSubscription subscription : subscriptions) {
            BigDecimal price = subscription.getMembershipPackage().getPrice();
            LocalDate purchaseDate = subscription.getPurchasedAt().atZone(VIETNAM).toLocalDate();
            byDate.get(purchaseDate).add(price);
            byPackage.computeIfAbsent(subscription.getMembershipPackage().getId(), ignored ->
                    new PackageBucket(subscription.getMembershipPackage().getName())).add(price);
        }

        BigDecimal totalRevenue = subscriptions.stream()
                .map(subscription -> subscription.getMembershipPackage().getPrice())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal average = subscriptions.isEmpty() ? BigDecimal.ZERO
                : totalRevenue.divide(BigDecimal.valueOf(subscriptions.size()), 0, RoundingMode.HALF_UP);
        BigDecimal maxDaily = byDate.values().stream().map(bucket -> bucket.revenue)
                .max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);

        List<DailyRevenueItem> dailyRevenue = byDate.entrySet().stream()
                .map(entry -> new DailyRevenueItem(entry.getKey(), String.format("%02d/%02d",
                        entry.getKey().getDayOfMonth(), entry.getKey().getMonthValue()), entry.getValue().revenue,
                        entry.getValue().transactions, percentage(entry.getValue().revenue, maxDaily)))
                .toList();

        List<PackageRevenueItem> packageRevenue = byPackage.entrySet().stream()
                .map(entry -> new PackageRevenueItem(entry.getKey(), entry.getValue().name,
                        entry.getValue().revenue, entry.getValue().transactions,
                        percentage(entry.getValue().revenue, totalRevenue)))
                .sorted((left, right) -> right.revenue().compareTo(left.revenue()))
                .toList();

        PackageRevenueItem bestPackage = packageRevenue.isEmpty() ? null : packageRevenue.getFirst();
        return new RevenueReportResponse(fromDate, toDate, totalRevenue, subscriptions.size(), average,
                bestPackage == null ? "Chưa có dữ liệu" : bestPackage.packageName(),
                bestPackage == null ? BigDecimal.ZERO : bestPackage.revenue(), dailyRevenue, packageRevenue);
    }

    private void validateRange(LocalDate fromDate, LocalDate toDate) {
        if (fromDate == null || toDate == null) {
            throw new IllegalArgumentException("Vui lòng chọn đầy đủ khoảng thời gian báo cáo.");
        }
        if (fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.");
        }
        if (ChronoUnit.DAYS.between(fromDate, toDate) > 366) {
            throw new IllegalArgumentException("Khoảng thời gian báo cáo không được vượt quá 12 tháng.");
        }
    }

    private int percentage(BigDecimal value, BigDecimal total) {
        if (total.signum() == 0) return 0;
        return value.multiply(BigDecimal.valueOf(100)).divide(total, 0, RoundingMode.HALF_UP).intValue();
    }

    private static class RevenueBucket {
        protected BigDecimal revenue = BigDecimal.ZERO;
        protected long transactions;

        protected void add(BigDecimal amount) {
            revenue = revenue.add(amount);
            transactions++;
        }
    }

    private static final class PackageBucket extends RevenueBucket {
        private final String name;

        private PackageBucket(String name) {
            this.name = name;
        }
    }
}
