package com.gymmanagement.api.auth.service;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.auth.service.email.EmailService;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile({"local", "dev"})
@ConditionalOnProperty(name = "auth.bootstrap-admin.enabled", havingValue = "true")
public class BootstrapAdminSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminSeeder.class);

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final String phone;
    private final String email;
    private final String temporaryPassword;

    public BootstrapAdminSeeder(
            AppUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService,
            @Value("${auth.bootstrap-admin.phone}") String phone,
            @Value("${auth.bootstrap-admin.email}") String email,
            @Value("${auth.bootstrap-admin.temporary-password}") String temporaryPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.phone = phone == null ? "" : phone.trim();
        this.email = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        this.temporaryPassword = temporaryPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        validateConfiguration();
        if (userRepository.findByPhone(phone).isPresent()) {
            log.info("Bootstrap admin account already exists");
            return;
        }
        if (userRepository.existsByEmail(email)) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_EMAIL đã được tài khoản khác sử dụng");
        }

        AppUser admin = new AppUser(
                phone,
                email,
                passwordEncoder.encode(temporaryPassword),
                UserRole.ADMIN,
                true);
        admin.setDisplayName("Quản trị viên");
        userRepository.save(admin);
        emailService.sendTemporaryPassword(email, "Quản trị viên", phone, temporaryPassword);
        log.info("Bootstrap admin account created for phone {}", phone);
    }

    private void validateConfiguration() {
        if (!phone.matches("^[0-9+]{9,15}$")) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_PHONE không phải số điện thoại hợp lệ");
        }
        if (email.isBlank() || !email.contains("@")) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_EMAIL không đúng định dạng");
        }
        if (temporaryPassword == null || temporaryPassword.length() < 8 || temporaryPassword.length() > 72) {
            throw new IllegalStateException(
                    "BOOTSTRAP_ADMIN_PASSWORD must contain between 8 and 72 characters");
        }
    }
}
