package com.gymmanagement.api.trainer.repository;

import com.gymmanagement.api.trainer.dto.TrainerOption;
import com.gymmanagement.api.trainer.entity.Trainer;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TrainerRepository extends JpaRepository<Trainer, UUID> {
    @Query("""
            select new com.gymmanagement.api.trainer.dto.TrainerOption(
                t.id, a.displayName, t.employeeCode,
                case when a.enabled = true and a.locked = false then true else false end)
            from Trainer t
            join t.account a
            order by a.displayName asc
            """)
    List<TrainerOption> findAllOptions();
    @Override
    @EntityGraph(attributePaths = "account")
    List<Trainer> findAll();

    @Override
    @EntityGraph(attributePaths = "account")
    Optional<Trainer> findById(UUID id);

    @EntityGraph(attributePaths = "account")
    Optional<Trainer> findByAccountId(UUID accountId);

    @EntityGraph(attributePaths = "account")
    List<Trainer> findBySpecializationContainingIgnoreCase(String specialization);

    boolean existsByEmployeeCode(String employeeCode);
    boolean existsByEmployeeCodeAndIdNot(String employeeCode, UUID id);
}
