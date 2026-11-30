package com.gymmanagement.api.attendance.repository;

import com.gymmanagement.api.attendance.entity.CheckInRecord;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CheckInRecordRepository extends JpaRepository<CheckInRecord, UUID> {
    @EntityGraph(attributePaths = {"subscription", "subscription.membershipPackage"})
    List<CheckInRecord> findByMemberIdOrderByCheckInTimeDesc(UUID memberId);

    @EntityGraph(attributePaths = {"member", "subscription", "subscription.membershipPackage",
            "performedBy", "performedBy.account"})
    List<CheckInRecord> findByCheckInTimeBetweenOrderByCheckInTimeDesc(Instant from, Instant to);

    @EntityGraph(attributePaths = {"member", "subscription", "subscription.membershipPackage",
            "performedBy", "performedBy.account"})
    List<CheckInRecord> findTop50ByOrderByCheckInTimeDesc();

    @EntityGraph(attributePaths = {"member", "subscription", "subscription.membershipPackage",
            "performedBy", "performedBy.account"})
    List<CheckInRecord> findByCheckOutTimeIsNullOrderByCheckInTimeDesc();

    List<CheckInRecord> findByMemberIdAndCheckOutTimeIsNullOrderByCheckInTimeDesc(UUID memberId);

    long countByCheckInTimeBetween(Instant from, Instant to);
    long countByCheckInTimeBetweenAndCheckOutTimeIsNull(Instant from, Instant to);
    long countByCheckInTimeBetweenAndCheckOutTimeIsNotNull(Instant from, Instant to);
    long countByCheckOutTimeIsNull();
}
