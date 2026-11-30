package com.gymmanagement.api.auth.service;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.core.annotation.Order;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile({"local", "dev"})
@ConditionalOnProperty(name = "auth.demo-seed.enabled", havingValue = "true")
@Order(1)
public class DemoUserSeeder implements ApplicationRunner {
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String password;

    public DemoUserSeeder(
            AppUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${auth.demo-seed.password}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (password == null || password.length() < 8 || password.length() > 72) {
            throw new IllegalStateException("DEMO_ACCOUNT_PASSWORD phải có từ 8 đến 72 ký tự");
        }

        List.of(
                new DemoAccount("0900000001", "member.demo@gym.local", "Hội viên Demo", UserRole.MEMBER),
                new DemoAccount("0900000002", "trainer.demo@gym.local", "Huấn luyện viên Demo", UserRole.TRAINER),
                new DemoAccount("0900000003", "reception.demo@gym.local", "Lễ tân Demo", UserRole.RECEPTIONIST))
                .forEach(account -> createIfMissing(account, password));

        // Tài khoản admin đặc biệt: đăng nhập bằng admin / admin
        createIfMissing(
                new DemoAccount("admin", "admin@gym.local", "Quản trị viên", UserRole.ADMIN),
                "admin");
    }

    private void createIfMissing(DemoAccount account, String rawPassword) {
        if (userRepository.existsByPhone(account.phone()) || userRepository.existsByEmail(account.email())) {
            return;
        }

        AppUser user = new AppUser(
                account.phone(),
                account.email(),
                passwordEncoder.encode(rawPassword),
                account.role(),
                false);
        user.setDisplayName(account.displayName());
        userRepository.save(user);
    }

    private record DemoAccount(String phone, String email, String displayName, UserRole role) {
    }
}
