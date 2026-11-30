package com.gymmanagement.api.auth.service.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "mail.delivery", havingValue = "console", matchIfMissing = true)
public class ConsoleEmailService implements EmailService {
    private static final Logger log = LoggerFactory.getLogger(ConsoleEmailService.class);

    @Override
    public void sendReceptionistTemporaryPassword(String email, String fullName, String phone, String temporaryPassword) {
        log.info("[MOCK EMAIL] Receptionist temporary-password notification prepared for {}", email);
    }

    @Override
    public void sendTemporaryPassword(String email, String fullName, String phone, String temporaryPassword) {
        log.info("[MOCK EMAIL] Temporary-password notification prepared for {}", email);
    }

    @Override
    public void sendTrainerTemporaryPassword(String email, String fullName, String phone, String temporaryPassword) {
        log.info("[MOCK EMAIL] Trainer temporary-password notification prepared for {}", email);
    }

    @Override
    public void sendPasswordReset(String email, String fullName, String phone, String temporaryPassword) {
        log.info("[MOCK EMAIL] Password-reset notification prepared for {}", email);
    }
}
