package com.gymmanagement.api.membership;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.member.entity.Gender;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.membership.entity.HoldRequest;
import com.gymmanagement.api.membership.entity.HoldRequestStatus;
import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.membership.entity.MembershipPackage;
import com.gymmanagement.api.membership.entity.SubscriptionStatus;
import com.gymmanagement.api.membership.repository.HoldRequestRepository;
import com.gymmanagement.api.membership.repository.MemberSubscriptionRepository;
import com.gymmanagement.api.membership.scheduler.HoldRequestScheduler;
import com.gymmanagement.api.membership.service.AdminHoldRequestService;
import com.gymmanagement.api.notification.service.NotificationService;
import com.gymmanagement.api.staff.entity.Admin;
import com.gymmanagement.api.staff.repository.AdminRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class HoldRequestLifecycleTest {

    private static final LocalDate SUB_START = LocalDate.of(2026, 11, 1);
    private static final LocalDate SUB_END = LocalDate.of(2027, 10, 31);
    private static final LocalDate HOLD_START = LocalDate.of(2026, 12, 1);
    private static final LocalDate HOLD_END = LocalDate.of(2027, 6, 1);

    @Test
    void approveFutureHoldKeepsSubscriptionActiveUntilStartDate() {
        Fixture f = new Fixture();
        long expectedHoldDays = ChronoUnit.DAYS.between(HOLD_START, HOLD_END) + 1;

        f.request.approve(f.admin, "Đã duyệt", Instant.now(), LocalDate.of(2026, 11, 26));

        assertThat(f.request.getStatus()).isEqualTo(HoldRequestStatus.APPROVED);
        assertThat(f.subscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(f.subscription.getEndDate()).isEqualTo(SUB_END.plusDays(expectedHoldDays));
        assertThat(f.subscription.getFrozenDaysTotal()).isEqualTo((int) expectedHoldDays);
    }

    @Test
    void approveOnStartDateImmediatelyActivatesHold() {
        Fixture f = new Fixture();

        f.request.approve(f.admin, "Đã duyệt", Instant.now(), HOLD_START);

        assertThat(f.subscription.getStatus()).isEqualTo(SubscriptionStatus.ON_HOLD);
    }

    @Test
    void approveLateWithinHoldWindowImmediatelyActivatesHold() {
        Fixture f = new Fixture();

        f.request.approve(f.admin, "Đã duyệt", Instant.now(), LocalDate.of(2026, 12, 5));

        assertThat(f.subscription.getStatus()).isEqualTo(SubscriptionStatus.ON_HOLD);
    }

    @Test
    void approveAfterRequestedEndDateThrowsException() {
        Fixture f = new Fixture();

        assertThatThrownBy(() -> f.request.approve(
                f.admin, "Đã duyệt", Instant.now(), HOLD_END.plusDays(1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("quá thời hạn");
        assertThat(f.subscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(f.subscription.getEndDate()).isEqualTo(SUB_END);
    }

    @Test
    void activeUpcomingAndFinishedPredicatesMatchHoldBoundaries() {
        Fixture f = new Fixture();
        f.request.approve(f.admin, "Đã duyệt", Instant.now(), LocalDate.of(2026, 11, 26));

        assertThat(f.request.isActiveOn(LocalDate.of(2026, 11, 30))).isFalse();
        assertThat(f.request.isUpcomingOn(LocalDate.of(2026, 11, 30))).isTrue();
        assertThat(f.request.isFinishedOn(LocalDate.of(2026, 11, 30))).isFalse();

        assertThat(f.request.isActiveOn(HOLD_START)).isTrue();
        assertThat(f.request.isUpcomingOn(HOLD_START)).isFalse();

        assertThat(f.request.isActiveOn(HOLD_END)).isTrue();
        assertThat(f.request.isFinishedOn(HOLD_END)).isFalse();

        assertThat(f.request.isActiveOn(HOLD_END.plusDays(1))).isFalse();
        assertThat(f.request.isFinishedOn(HOLD_END.plusDays(1))).isTrue();
    }

    @Test
    void endEarlyBeforeStartDateCancelsUpcomingHoldAndRestoresEndDate() {
        Fixture f = new Fixture();
        f.request.approve(f.admin, "Đã duyệt", Instant.now(), LocalDate.of(2026, 11, 26));

        f.request.endEarly(LocalDate.of(2026, 11, 28), Instant.now());

        assertThat(f.subscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(f.subscription.getEndDate()).isEqualTo(SUB_END);
        assertThat(f.subscription.getFrozenDaysTotal()).isZero();
        assertThat(f.request.isEndedEarly()).isTrue();
        assertThat(f.request.getActualEndDate()).isNull();
    }

    @Test
    void endEarlyDuringHoldDeductsOnlyUnusedDays() {
        Fixture f = new Fixture();
        f.request.approve(f.admin, "Đã duyệt", Instant.now(), LocalDate.of(2026, 11, 26));
        f.subscription.beginApprovedHold(); // giả lập scheduler chạy ngày 01/12

        f.request.endEarly(LocalDate.of(2026, 12, 10), Instant.now());

        assertThat(f.subscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(f.subscription.getEndDate()).isEqualTo(SUB_END.plusDays(9)); // 01/12 -> 09/12 = 9 ngày
        assertThat(f.subscription.getFrozenDaysTotal()).isEqualTo(9);
        assertThat(f.request.getActualEndDate()).isEqualTo(LocalDate.of(2026, 12, 9));
    }

    @Test
    void schedulerKeepsUpcomingHoldActiveThenActivatesOnStartDateAndFinishesAfterEndDate() {
        Fixture f = new Fixture();
        f.request.approve(f.admin, "Đã duyệt", Instant.now(), LocalDate.of(2026, 11, 26));

        HoldRequestRepository holdRepo = mock(HoldRequestRepository.class);
        MemberSubscriptionRepository subRepo = mock(MemberSubscriptionRepository.class);
        NotificationService notificationService = mock(NotificationService.class);

        when(subRepo.findByStatusAndEndDateBefore(any(), any())).thenReturn(Collections.emptyList());
        when(subRepo.findByStatusAndStartDateLessThanEqual(any(), any())).thenReturn(Collections.emptyList());
        when(holdRepo.findByStatusOrderBySubmittedAtAsc(HoldRequestStatus.APPROVED))
                .thenReturn(List.of(f.request));

        HoldRequestScheduler scheduler = new HoldRequestScheduler(holdRepo, subRepo, notificationService);

        // 1. Trước ngày bắt đầu (27/11): giữ nguyên ACTIVE, không gửi thông báo
        scheduler.updateHoldStatuses(LocalDate.of(2026, 11, 27));
        assertThat(f.subscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        verify(notificationService, never()).sendSystemNotification(any(), any(), any());

        // 2. Tới ngày bắt đầu (01/12): chuyển ON_HOLD, gửi "Bắt đầu bảo lưu"
        scheduler.updateHoldStatuses(HOLD_START);
        assertThat(f.subscription.getStatus()).isEqualTo(SubscriptionStatus.ON_HOLD);
        verify(notificationService).sendSystemNotification(
                eq(f.memberAccount), eq("Bắt đầu bảo lưu"), any());

        // 3. Sau ngày kết thúc (02/06): chuyển lại ACTIVE, gửi "Kết thúc bảo lưu"
        scheduler.updateHoldStatuses(HOLD_END.plusDays(1));
        assertThat(f.subscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        verify(notificationService).sendSystemNotification(
                eq(f.memberAccount), eq("Kết thúc bảo lưu"), any());
    }

    @Test
    void schedulerSelfHealsLegacyPrematureOnHoldWithoutSendingFinishNotification() {
        Fixture f = new Fixture();
        f.request.approve(f.admin, "Đã duyệt", Instant.now(), LocalDate.of(2026, 11, 26));
        f.subscription.setStatus(SubscriptionStatus.ON_HOLD); // dữ liệu cũ bị ON_HOLD sớm

        HoldRequestRepository holdRepo = mock(HoldRequestRepository.class);
        MemberSubscriptionRepository subRepo = mock(MemberSubscriptionRepository.class);
        NotificationService notificationService = mock(NotificationService.class);

        when(subRepo.findByStatusAndEndDateBefore(any(), any())).thenReturn(Collections.emptyList());
        when(subRepo.findByStatusAndStartDateLessThanEqual(any(), any())).thenReturn(Collections.emptyList());
        when(holdRepo.findByStatusOrderBySubmittedAtAsc(HoldRequestStatus.APPROVED))
                .thenReturn(List.of(f.request));

        HoldRequestScheduler scheduler = new HoldRequestScheduler(holdRepo, subRepo, notificationService);
        scheduler.updateHoldStatuses(LocalDate.of(2026, 11, 27));

        assertThat(f.subscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        verify(notificationService, never()).sendSystemNotification(any(), eq("Kết thúc bảo lưu"), any());
    }

    @Test
    void adminApproveServiceSendsFutureStartClarificationMessage() {
        LocalDate futureStart = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(5);
        LocalDate futureEnd = futureStart.plusMonths(6);
        Fixture f = new Fixture(futureStart, futureEnd);

        HoldRequestRepository holdRepo = mock(HoldRequestRepository.class);
        AdminRepository adminRepo = mock(AdminRepository.class);
        NotificationService notificationService = mock(NotificationService.class);

        UUID reqId = UUID.randomUUID();
        UUID adminAccId = UUID.randomUUID();
        when(holdRepo.findById(reqId)).thenReturn(Optional.of(f.request));
        when(adminRepo.findByAccountId(adminAccId)).thenReturn(Optional.of(f.admin));

        AdminHoldRequestService service = new AdminHoldRequestService(holdRepo, adminRepo, notificationService);
        service.approveRequest(reqId, adminAccId);

        assertThat(f.subscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(f.member.getMembershipEndDate()).isEqualTo(f.subscription.getEndDate());
        verify(notificationService).sendSystemNotification(
                eq(f.memberAccount),
                eq("Phê duyệt bảo lưu"),
                contains("Gói tập vẫn hoạt động bình thường đến hết ngày " + futureStart.minusDays(1)));
    }

    private static final class Fixture {
        private final AppUser memberAccount;
        private final Member member;
        private final Admin admin;
        private final MemberSubscription subscription;
        private final HoldRequest request;

        private Fixture() {
            this(HOLD_START, HOLD_END);
        }

        private Fixture(LocalDate reqStart, LocalDate reqEnd) {
            AppUser adminAccount = new AppUser("0900000099", "admin@test.local", "hash", UserRole.ADMIN, false);
            memberAccount = new AppUser("0900000001", "member@test.local", "hash", UserRole.MEMBER, false);
            member = new Member(
                    "Hội viên test", memberAccount.getPhone(), memberAccount.getEmail(),
                    LocalDate.of(2000, 1, 1), Gender.MALE, "012345678901",
                    "TP.HCM", null, memberAccount);
            admin = new Admin(adminAccount, "ADM-01", LocalDate.of(2025, 1, 1), "SUPER");
            MembershipPackage pkg = new MembershipPackage(
                    "PKG-12M", "Gói 12 tháng", "Gói kiểm thử bảo lưu", 365,
                    BigDecimal.valueOf(5_000_000), 0, adminAccount);
            LocalDate effectiveEnd = SUB_END.isBefore(reqStart) ? reqStart.plusMonths(6) : SUB_END;
            subscription = new MemberSubscription(member, pkg, adminAccount, SUB_START, effectiveEnd);
            request = new HoldRequest(subscription, reqStart, reqEnd, "Đi công tác dài hạn");
        }
    }
}
