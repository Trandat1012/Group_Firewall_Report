package com.gymmanagement.api.auth.service.email;

public interface EmailService {
    void sendTemporaryPassword(String email, String fullName, String phone, String temporaryPassword);
    void sendTrainerTemporaryPassword(String email, String fullName, String phone, String temporaryPassword);
    void sendReceptionistTemporaryPassword(String email, String fullName, String phone, String temporaryPassword);
    void sendPasswordReset(String email, String fullName, String phone, String temporaryPassword);
}
