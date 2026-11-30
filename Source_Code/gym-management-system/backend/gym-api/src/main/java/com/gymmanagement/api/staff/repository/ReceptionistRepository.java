package com.gymmanagement.api.staff.repository;

import com.gymmanagement.api.staff.entity.Receptionist;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

public interface ReceptionistRepository extends JpaRepository<Receptionist, UUID>, JpaSpecificationExecutor<Receptionist> {
    @Override
    @EntityGraph(attributePaths = "account")
    Page<Receptionist> findAll(Specification<Receptionist> specification, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "account")
    Optional<Receptionist> findById(UUID id);

    @EntityGraph(attributePaths = "account")
    Optional<Receptionist> findByAccountId(UUID accountId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select r from Receptionist r join fetch r.account where r.id = :id")
    Optional<Receptionist> findForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);
}
