package com.gymmanagement.api.auth.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

@Component
public class TemporaryPasswordGenerator {
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String SPECIAL = "@#$%";
    private static final String ALL = UPPER + LOWER + DIGITS + SPECIAL;
    private final SecureRandom random = new SecureRandom();

    public String generate() {
        char[] password = new char[12];
        password[0] = pick(UPPER);
        password[1] = pick(LOWER);
        password[2] = pick(DIGITS);
        password[3] = pick(SPECIAL);
        for (int index = 4; index < password.length; index++) {
            password[index] = pick(ALL);
        }
        for (int index = password.length - 1; index > 0; index--) {
            int swapIndex = random.nextInt(index + 1);
            char value = password[index];
            password[index] = password[swapIndex];
            password[swapIndex] = value;
        }
        return new String(password);
    }

    private char pick(String source) {
        return source.charAt(random.nextInt(source.length()));
    }
}
