package com.gymmanagement.api.membership.repository;

import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.membership.entity.SubscriptionStatus;
import java.time.LocalDate;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.query.Param;

public interface MemberSubscriptionRepository extends JpaRepository<MemberSubscription, UUID> {
    @EntityGraph(attributePaths = "membershipPackage")
    List<MemberSubscription> findByMemberIdOrderByStartDateDesc(UUID memberId);
    List<MemberSubscription> findByMembershipPackageId(UUID packageId);
    @EntityGraph(attributePaths = "membershipPackage")
    Optional<MemberSubscription> findFirstByMemberIdAndStatusOrderByEndDateDesc(UUID memberId, SubscriptionStatus status);
    @EntityGraph(attributePaths = "membershipPackage")
    List<MemberSubscription> findByMemberIdAndStatusInOrderByEndDateDesc(UUID memberId, List<SubscriptionStatus> statuses);

    @EntityGraph(attributePaths = {"member", "membershipPackage"})
    @Query("""
            select s from MemberSubscription s
            where s.member.id in :memberIds and s.status in :statuses
            order by s.endDate desc, s.updatedAt desc
            """)
    List<MemberSubscription> findCurrentForMembers(
            @Param("memberIds") List<UUID> memberIds,
            @Param("statuses") List<SubscriptionStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from MemberSubscription s where s.id = :id")
    Optional<MemberSubscription> findLockedById(@Param("id") UUID id);

    List<MemberSubscription> findByStatusAndEndDateBefore(SubscriptionStatus status, LocalDate date);
    List<MemberSubscription> findByStatusAndStartDateLessThanEqual(SubscriptionStatus status, LocalDate date);

    @Query("""
            select s from MemberSubscription s
            join fetch s.membershipPackage p
            where s.purchasedAt >= :from and s.purchasedAt < :toExclusive
              and s.status in :statuses
            order by s.purchasedAt
            """)
    List<MemberSubscription> findRevenueSubscriptions(
            @Param("from") Instant from,
            @Param("toExclusive") Instant toExclusive,
            @Param("statuses") List<SubscriptionStatus> statuses);

    @Query("""
            select s from MemberSubscription s
            join fetch s.membershipPackage p
            where s.purchasedAt >= :from and s.purchasedAt < :toExclusive
              and s.status in :statuses
              and p.id = :packageId
            order by s.purchasedAt
            """)
    List<MemberSubscription> findRevenueSubscriptionsByPackage(
            @Param("from") Instant from,
            @Param("toExclusive") Instant toExclusive,
            @Param("statuses") List<SubscriptionStatus> statuses,
            @Param("packageId") UUID packageId);
}
