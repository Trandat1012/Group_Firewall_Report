package com.gymmanagement.api.membership.repository;

import com.gymmanagement.api.membership.entity.MembershipPackage;
import com.gymmanagement.api.membership.entity.PackageStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MembershipPackageRepository extends JpaRepository<MembershipPackage, UUID> {
    Optional<MembershipPackage> findByPackageCode(String packageCode);
    List<MembershipPackage> findByStatusOrderByNameAsc(PackageStatus status);
    boolean existsByPackageCode(String packageCode);
    boolean existsByPackageCodeAndIdNot(String packageCode, UUID id);
}
