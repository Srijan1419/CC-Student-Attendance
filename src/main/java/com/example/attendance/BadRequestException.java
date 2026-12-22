package com.example.attendance;

/** The request is not valid. The message is safe to send back to the caller. */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
