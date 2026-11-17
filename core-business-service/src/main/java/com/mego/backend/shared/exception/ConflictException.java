package com.mego.backend.shared.exception;

import lombok.Getter;

@Getter
public class ConflictException extends RuntimeException {

    private final String latestStatus;

    public ConflictException(String message) {
        super(message);
        this.latestStatus = null;
    }

    public ConflictException(String message, String latestStatus) {
        super(message);
        this.latestStatus = latestStatus;
    }
}
