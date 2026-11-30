package com.gymmanagement.api.membership.repository;

import com.gymmanagement.api.membership.entity.HoldRequest;
import com.gymmanagement.api.membership.entity.HoldRequestStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HoldRequestRepository extends JpaRepository<HoldRequest, UUID> {
    List<HoldRequest> findBySubscriptionMemberIdOrderBySubmittedAtDesc(UUID memberId);
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"subscription", "subscription.member"})
    List<HoldRequest> findByStatusOrderBySubmittedAtAsc(HoldRequestStatus status);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"subscription", "subscription.member"})
    org.springframework.data.domain.Page<HoldRequest> findByStatus(HoldRequestStatus status, org.springframework.data.domain.Pageable pageable);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"subscription", "subscription.member"})
    org.springframework.data.domain.Page<HoldRequest> findAllBy(org.springframework.data.domain.Pageable pageable);

}
