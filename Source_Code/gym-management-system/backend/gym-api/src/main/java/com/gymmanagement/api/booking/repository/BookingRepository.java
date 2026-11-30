package com.gymmanagement.api.booking.repository;

import com.gymmanagement.api.booking.dto.ScheduleBookingRow;
import com.gymmanagement.api.booking.entity.Booking;
import com.gymmanagement.api.booking.entity.BookingStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, UUID>, JpaSpecificationExecutor<Booking> {
    @Override
    @EntityGraph(attributePaths = {"member", "trainer", "trainer.account",
            "subscription", "subscription.membershipPackage"})
    List<Booking> findAll(Specification<Booking> specification, Sort sort);
    @EntityGraph(attributePaths = {"member", "member.account", "trainer", "trainer.account",
            "subscription", "subscription.membershipPackage", "availability"})
    List<Booking> findByMemberIdOrderByScheduledStartAtDesc(UUID memberId);

    @EntityGraph(attributePaths = {"member", "member.account", "trainer", "trainer.account"})
    List<Booking> findByMemberAccountIdAndStatusOrderByScheduledStartAtDesc(
            UUID accountId, BookingStatus status);

    @EntityGraph(attributePaths = {"member", "member.account", "trainer", "trainer.account",
            "subscription", "subscription.membershipPackage", "availability"})
    List<Booking> findByTrainerIdOrderByScheduledStartAtDesc(UUID trainerId);

    @EntityGraph(attributePaths = {"member", "member.account", "trainer", "trainer.account",
            "subscription", "subscription.membershipPackage", "availability"})
    List<Booking> findByTrainerIdAndStatusOrderByScheduledStartAtAsc(UUID trainerId, BookingStatus status);

    @EntityGraph(attributePaths = {"member", "member.account", "trainer", "trainer.account",
            "subscription", "subscription.membershipPackage", "availability", "cancelledBy"})
    Optional<Booking> findWithDetailsById(UUID id);

    @Query("""
            select new com.gymmanagement.api.booking.dto.ScheduleBookingRow(
                b.id, b.scheduledStartAt, b.scheduledEndAt, b.status,
                m.id, m.fullName, m.phone, m.avatarUrl,
                t.id, t.employeeCode, t.avatarUrl, ta.displayName)
            from Booking b
            join b.member m
            join b.trainer t
            join t.account ta
            where b.scheduledStartAt >= :from and b.scheduledStartAt < :to
            order by b.scheduledStartAt asc
            """)
    List<ScheduleBookingRow> findScheduleRowsBetween(@Param("from") Instant from, @Param("to") Instant to);

    @Query("""
            select new com.gymmanagement.api.booking.dto.ScheduleBookingRow(
                b.id, b.scheduledStartAt, b.scheduledEndAt, b.status,
                m.id, m.fullName, m.phone, m.avatarUrl,
                t.id, t.employeeCode, t.avatarUrl, ta.displayName)
            from Booking b
            join b.member m
            join b.trainer t
            join t.account ta
            where b.scheduledStartAt >= :from
            order by b.scheduledStartAt asc
            """)
    List<ScheduleBookingRow> findScheduleRowsFrom(@Param("from") Instant from);

    @Query("""
            select new com.gymmanagement.api.booking.dto.ScheduleBookingRow(
                b.id, b.scheduledStartAt, b.scheduledEndAt, b.status,
                m.id, m.fullName, m.phone, m.avatarUrl,
                t.id, t.employeeCode, t.avatarUrl, ta.displayName)
            from Booking b
            join b.member m
            join b.trainer t
            join t.account ta
            where b.scheduledStartAt < :to
            order by b.scheduledStartAt asc
            """)
    List<ScheduleBookingRow> findScheduleRowsUntil(@Param("to") Instant to);

    @EntityGraph(attributePaths = {"member", "member.account", "trainer", "trainer.account",
            "subscription", "availability"})
    List<Booking> findByScheduledStartAtBetweenOrderByScheduledStartAtAsc(Instant from, Instant to);

    @EntityGraph(attributePaths = {"member", "member.account", "trainer", "trainer.account",
            "subscription", "availability"})
    List<Booking> findByScheduledStartAtGreaterThanEqualOrderByScheduledStartAtAsc(Instant from);

    @EntityGraph(attributePaths = {"member", "member.account", "trainer", "trainer.account",
            "subscription", "availability"})
    List<Booking> findByScheduledStartAtLessThanOrderByScheduledStartAtAsc(Instant to);

    @EntityGraph(attributePaths = {"member", "member.account", "trainer", "trainer.account",
            "subscription", "subscription.membershipPackage", "availability"})
    List<Booking> findAllByOrderByScheduledStartAtDesc();

    List<Booking> findByStatusAndScheduledStartAtLessThan(BookingStatus status, Instant instant);
    boolean existsByAvailabilityIdAndStatusIn(UUID availabilityId, Collection<BookingStatus> statuses);
    long countBySubscriptionIdAndStatusIn(UUID subscriptionId, Collection<BookingStatus> statuses);

    @Query("""
            select b.subscription.id, count(b)
            from Booking b
            where b.subscription.id in :subscriptionIds and b.status in :statuses
            group by b.subscription.id
            """)
    List<Object[]> countBySubscriptionIdsAndStatuses(
            @Param("subscriptionIds") Collection<UUID> subscriptionIds,
            @Param("statuses") Collection<BookingStatus> statuses);
    boolean existsByTrainerIdAndMemberId(UUID trainerId, UUID memberId);

    boolean existsByTrainerIdAndStatusInAndScheduledStartAtLessThanAndScheduledEndAtGreaterThan(
            UUID trainerId,
            Collection<BookingStatus> statuses,
            Instant requestedEnd,
            Instant requestedStart);

    boolean existsByMemberIdAndStatusInAndScheduledStartAtLessThanAndScheduledEndAtGreaterThan(
            UUID memberId,
            Collection<BookingStatus> statuses,
            Instant requestedEnd,
            Instant requestedStart);
}
