package com.gymmanagement.api.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.membership.entity.MembershipPackage;
import com.gymmanagement.api.membership.repository.MemberSubscriptionRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RevenueReportServiceTest {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    @Test
    void aggregatesPaidSubscriptionsByDayAndPackage() {
        MemberSubscriptionRepository repository = mock(MemberSubscriptionRepository.class);
        RevenueReportService service = new RevenueReportService(repository);
        LocalDate reportDate = LocalDate.of(2026, 10, 6);
        UUID packageId = UUID.randomUUID();

        MembershipPackage membershipPackage = mock(MembershipPackage.class);
        when(membershipPackage.getId()).thenReturn(packageId);
        when(membershipPackage.getName()).thenReturn("Premium 12 tháng");
        when(membershipPackage.getPrice()).thenReturn(new BigDecimal("1200000"));

        MemberSubscription first = subscription(membershipPackage, reportDate, 8);
        MemberSubscription second = subscription(membershipPackage, reportDate, 13);
        when(repository.findRevenueSubscriptions(any(), any(), any())).thenReturn(List.of(first, second));

        var report = service.report(reportDate, reportDate, null);

        assertThat(report.totalRevenue()).isEqualByComparingTo("2400000");
        assertThat(report.totalTransactions()).isEqualTo(2);
        assertThat(report.averageTransaction()).isEqualByComparingTo("1200000");
        assertThat(report.bestSellingPackage()).isEqualTo("Premium 12 tháng");
        assertThat(report.dailyRevenue()).singleElement().satisfies(day -> {
            assertThat(day.revenue()).isEqualByComparingTo("2400000");
            assertThat(day.percentage()).isEqualTo(100);
        });
    }

    private MemberSubscription subscription(MembershipPackage membershipPackage, LocalDate date, int hour) {
        MemberSubscription subscription = mock(MemberSubscription.class);
        when(subscription.getMembershipPackage()).thenReturn(membershipPackage);
        when(subscription.getPurchasedAt()).thenReturn(date.atTime(hour, 0).atZone(VIETNAM).toInstant());
        return subscription;
    }
}
