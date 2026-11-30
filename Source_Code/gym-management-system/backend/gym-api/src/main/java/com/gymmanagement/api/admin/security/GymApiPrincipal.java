package com.gymmanagement.api.admin.security;

import java.io.Serial;
import java.io.Serializable;
import org.springframework.security.core.AuthenticatedPrincipal;

public final class GymApiPrincipal implements AuthenticatedPrincipal, Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final String id;
    private final String fullName;
    private final String phone;
    private final String email;
    private final String role;
    private String accessToken;
    private String refreshToken;
    private long credentialVersion;

    public GymApiPrincipal(
            String id,
            String fullName,
            String phone,
            String email,
            String role,
            String accessToken,
            String refreshToken) {
        this.id = id;
        this.fullName = fullName;
        this.phone = phone;
        this.email = email;
        this.role = role;
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
    }

    @Override
    public String getName() { return phone; }
    public String id() { return id; }
    public String fullName() { return fullName; }
    public String phone() { return phone; }
    public String email() { return email; }
    public String role() { return role; }
    public long credentialVersion() { return credentialVersion; }
    public void setCredentialVersion(long version) { this.credentialVersion = version; }
    public synchronized String accessToken() { return accessToken; }
    public synchronized String refreshToken() { return refreshToken; }

    public synchronized void updateTokens(String accessToken, String refreshToken) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
    }
}
