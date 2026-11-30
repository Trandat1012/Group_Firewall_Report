package com.gymmanagement.api.auth.repository;

import com.gymmanagement.api.auth.entity.AppUser;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {
    Optional<AppUser> findByPhone(String phone);
    Optional<AppUser> findByPhoneAndEmailIgnoreCase(String phone, String email);
    boolean existsByPhone(String phone);
    boolean existsByEmail(String email);
    boolean existsByPhoneAndIdNot(String phone, UUID id);
    boolean existsByEmailAndIdNot(String email, UUID id);
}
