package com.ban.vehicle_management.shared.exception;

public class ConflictException extends RuntimeException {
    private final String code;
    private final String field;

    public ConflictException(String message) {
        this(message, null, null);
    }

    public ConflictException(String message, String code, String field) {
        super(message);
        this.code = code;
        this.field = field;
    }

    public String code() { return code; }

    public String field() { return field; }
}
