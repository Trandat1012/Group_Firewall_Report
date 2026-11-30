package com.gymmanagement.api.booking.service;

import com.gymmanagement.api.booking.dto.TrainingHistoryDtos.TrainingHistoryResponse;
import com.gymmanagement.api.booking.dto.TrainingHistoryDtos.TrainingHistoryStats;
import com.gymmanagement.api.booking.dto.TrainingHistoryDtos.TrainingSessionHistoryItem;
import com.gymmanagement.api.booking.entity.Booking;
import com.gymmanagement.api.booking.entity.BookingStatus;
import com.gymmanagement.api.booking.entity.TrainingSession;
import com.gymmanagement.api.booking.repository.BookingRepository;
import com.gymmanagement.api.booking.repository.TrainingSessionRepository;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TrainingHistoryService {
    private static final List<BookingStatus> ACTIVE_BOOKINGS = List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);
    private final BookingRepository bookingRepository;
    private final TrainingSessionRepository trainingSessionRepository;

    public TrainingHistoryService(
            BookingRepository bookingRepository,
            TrainingSessionRepository trainingSessionRepository) {
        this.bookingRepository = bookingRepository;
        this.trainingSessionRepository = trainingSessionRepository;
    }

    @Transactional(readOnly = true)
    public TrainingHistoryResponse findAll(
            String query, UUID trainerId, BookingStatus status, Instant from, Instant to) {
        List<Booking> bookings = bookingRepository.findAll(
                buildSpecification(query, trainerId, status, from, to),
                Sort.by(Sort.Direction.DESC, "scheduledStartAt"));

        TrainingHistoryStats stats = new TrainingHistoryStats(
                bookings.size(),
                bookings.stream().filter(b -> b.getStatus() == BookingStatus.CONFIRMED).count(),
                bookings.stream().filter(b -> b.getStatus() == BookingStatus.COMPLETED).count(),
                bookings.stream().filter(b -> isCancelledOrRejected(b.getStatus())).count());

        if (bookings.isEmpty()) {
            return new TrainingHistoryResponse(List.of(), stats);
        }

        List<UUID> bookingIds = bookings.stream().map(Booking::getId).toList();
        Map<UUID, TrainingSession> sessionsByBookingId = trainingSessionRepository
                .findByBookingIdIn(bookingIds)
                .stream()
                .collect(Collectors.toMap(
                        s -> s.getBooking().getId(),
                        Function.identity(),
                        (existing, replacement) -> existing));

        Set<UUID> subscriptionIds = bookings.stream()
                .map(b -> b.getSubscription().getId())
                .collect(Collectors.toSet());
        Map<UUID, Long> activeCountsBySubscriptionId = new HashMap<>();
        for (Object[] row : bookingRepository.countBySubscriptionIdsAndStatuses(subscriptionIds, ACTIVE_BOOKINGS)) {
            UUID subId = (UUID) row[0];
            long count = row[1] instanceof Number n ? n.longValue() : 0L;
            activeCountsBySubscriptionId.put(subId, count);
        }

        List<TrainingSessionHistoryItem> items = bookings.stream()
                .map(booking -> toItem(
                        booking,
                        sessionsByBookingId.get(booking.getId()),
                        activeCountsBySubscriptionId.getOrDefault(booking.getSubscription().getId(), 0L)))
                .toList();

        return new TrainingHistoryResponse(items, stats);
    }

    private Specification<Booking> buildSpecification(
            String query, UUID trainerId, BookingStatus status, Instant from, Instant to) {
        return (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (trainerId != null) {
                predicates.add(cb.equal(root.get("trainer").get("id"), trainerId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("scheduledStartAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.get("scheduledStartAt"), to));
            }
            if (query != null && !query.isBlank()) {
                String escaped = query.trim().toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
                String pattern = "%" + escaped + "%";
                var member = root.join("member", JoinType.LEFT);
                var trainerAccount = root.join("trainer", JoinType.LEFT).join("account", JoinType.LEFT);
                predicates.add(cb.or(
                        cb.like(cb.lower(member.get("fullName")), pattern, '\\'),
                        cb.like(cb.lower(member.get("phone")), pattern, '\\'),
                        cb.like(cb.lower(trainerAccount.get("displayName")), pattern, '\\')));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private TrainingSessionHistoryItem toItem(
            Booking booking, TrainingSession session, long activeBookingCount) {
        var member = booking.getMember();
        var trainer = booking.getTrainer();
        var subscription = booking.getSubscription();
        int effectiveRemaining = Math.max(0,
                subscription.getRemainingPtSessions() - Math.toIntExact(activeBookingCount));
        return new TrainingSessionHistoryItem(
                booking.getId().toString(), booking.getScheduledStartAt(), booking.getScheduledEndAt(),
                member.getId().toString(), member.getFullName(), member.getPhone(), member.getAvatarUrl(),
                trainer.getId().toString(), trainer.getAccount().getDisplayName(), trainer.getAvatarUrl(),
                subscription.getMembershipPackage().getName(), effectiveRemaining,
                booking.getStatus().name(), statusLabel(booking.getStatus()), statusCss(booking.getStatus()),
                booking.getConfirmedAt(), booking.getCompletedAt(), session == null ? null : session.getNote());
    }

    private boolean isCancelledOrRejected(BookingStatus status) {
        return status == BookingStatus.REJECTED || status == BookingStatus.CANCELLED
                || status == BookingStatus.CANCELLED_BY_MEMBER || status == BookingStatus.CANCELLED_BY_TRAINER
                || status == BookingStatus.EXPIRED;
    }

    private String statusLabel(BookingStatus status) {
        return switch (status) {
            case PENDING -> "Chờ PT xác nhận";
            case CONFIRMED -> "PT đã xác nhận";
            case COMPLETED -> "Đã hoàn thành";
            case REJECTED -> "PT từ chối";
            case CANCELLED_BY_MEMBER -> "Hội viên đã hủy";
            case CANCELLED_BY_TRAINER -> "PT đã hủy";
            case CANCELLED -> "Đã hủy";
            case EXPIRED -> "Đã hết hạn";
        };
    }

    private String statusCss(BookingStatus status) {
        return switch (status) {
            case CONFIRMED -> "status-active";
            case COMPLETED -> "status-completed";
            case PENDING -> "status-pending";
            default -> "status-inactive";
        };
    }
}
