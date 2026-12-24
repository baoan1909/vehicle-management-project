package com.ban.vehicle_management.shared.exception;

public class BadRequestException extends RuntimeException {
    private final String code;
    private final String field;

    public BadRequestException(String message) {
        this(message, null, null);
    }

    public BadRequestException(String message, String code, String field) {
        super(message);
        this.code = code;
        this.field = field;
    }

    public String code() { return code; }

    public String field() { return field; }
}


