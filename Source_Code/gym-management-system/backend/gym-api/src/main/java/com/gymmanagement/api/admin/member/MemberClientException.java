package com.gymmanagement.api.admin.member;

public class MemberClientException extends RuntimeException {
    public MemberClientException(String message, Throwable cause) {
        super(message, cause);
    }
}
