package com.gymmanagement.api.member.repository;

import com.gymmanagement.api.member.entity.Member;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

public interface MemberRepository extends JpaRepository<Member, UUID>, JpaSpecificationExecutor<Member> {
    @Override
    @EntityGraph(attributePaths = "account")
    Page<Member> findAll(Specification<Member> specification, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "account")
    Optional<Member> findById(UUID id);

    Optional<Member> findByMemberCode(String memberCode);
    @EntityGraph(attributePaths = "account")
    Optional<Member> findByAccountId(UUID accountId);
    @EntityGraph(attributePaths = "account")
    Optional<Member> findByPhone(String phone);
    @EntityGraph(attributePaths = "account")
    java.util.List<Member> findTop8ByPhoneStartingWithOrderByFullNameAsc(String phone);
    boolean existsByCitizenId(String citizenId);
    boolean existsByCitizenIdAndIdNot(String citizenId, UUID id);
}
