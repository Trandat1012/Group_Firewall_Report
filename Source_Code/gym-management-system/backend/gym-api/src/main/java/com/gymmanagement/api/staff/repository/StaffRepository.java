package com.gymmanagement.api.staff.repository;

import com.gymmanagement.api.staff.entity.Staff;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StaffRepository extends JpaRepository<Staff, UUID> {
    Optional<Staff> findByEmployeeCode(String employeeCode);
    Optional<Staff> findByAccountId(UUID accountId);
    boolean existsByEmployeeCode(String employeeCode);
    boolean existsByEmployeeCodeAndIdNot(String employeeCode, UUID id);
}
