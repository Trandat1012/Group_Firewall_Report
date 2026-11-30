package com.gymmanagement.api.membership.scheduler;

import com.gymmanagement.api.membership.entity.HoldRequest;
import com.gymmanagement.api.membership.entity.HoldRequestStatus;
import com.gymmanagement.api.membership.entity.SubscriptionStatus;
import com.gymmanagement.api.membership.repository.HoldRequestRepository;
import com.gymmanagement.api.membership.repository.MemberSubscriptionRepository;
import com.gymmanagement.api.notification.service.NotificationService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class HoldRequestScheduler {

    private final HoldRequestRepository holdRequestRepository;
    private final MemberSubscriptionRepository memberSubscriptionRepository;
    private final NotificationService notificationService;

    public HoldRequestScheduler(HoldRequestRepository holdRequestRepository,
                                MemberSubscriptionRepository memberSubscriptionRepository,
                                NotificationService notificationService) {
        this.holdRequestRepository = holdRequestRepository;
        this.memberSubscriptionRepository = memberSubscriptionRepository;
        this.notificationService = notificationService;
    }

    @Scheduled(cron = "0 0 0 * * *")
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void updateHoldStatuses() {
        updateHoldStatuses(LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")));
    }

    @Transactional
    public void updateHoldStatuses(LocalDate today) {
        memberSubscriptionRepository.findByStatusAndEndDateBefore(SubscriptionStatus.ACTIVE, today)
                .forEach(subscription -> subscription.setStatus(SubscriptionStatus.EXPIRED));
        memberSubscriptionRepository.findByStatusAndStartDateLessThanEqual(SubscriptionStatus.SCHEDULED, today)
                .forEach(subscription -> subscription.setStatus(SubscriptionStatus.ACTIVE));
        List<HoldRequest> approved = holdRequestRepository
                .findByStatusOrderBySubmittedAtAsc(HoldRequestStatus.APPROVED);
        var requestsBySubscription = approved.stream().collect(
                Collectors.groupingBy(req -> req.getSubscription().getId() != null
                        ? req.getSubscription().getId()
                        : req.getSubscription()));
        for (List<HoldRequest> requests : requestsBySubscription.values()) {
            var subscription = requests.get(0).getSubscription();

            boolean holdActiveToday = requests.stream().anyMatch(req -> req.isActiveOn(today));
            boolean allFinished = requests.stream().allMatch(req -> req.isFinishedOn(today));

            if (holdActiveToday && subscription.getStatus() == SubscriptionStatus.ACTIVE) {
                subscription.beginApprovedHold();
                memberSubscriptionRepository.save(subscription);
                notificationService.sendSystemNotification(
                        subscription.getMember().getAccount(),
                        "Bắt đầu bảo lưu",
                        "Gói tập của bạn đã chuyển sang trạng thái bảo lưu.");
            } else if (!holdActiveToday && subscription.getStatus() == SubscriptionStatus.ON_HOLD) {
                subscription.finishApprovedHold();
                memberSubscriptionRepository.save(subscription);
                if (allFinished) {
                    notificationService.sendSystemNotification(
                            subscription.getMember().getAccount(),
                            "Kết thúc bảo lưu",
                            "Thời gian bảo lưu đã kết thúc. Gói tập của bạn đã hoạt động trở lại.");
                }
            }
        }
    }
}
