package com.banking.system1.service;

import org.springframework.http.HttpStatus;

public class System2UnavailableException extends RuntimeException {

    private final HttpStatus httpStatus;
    private final String errorCode;

    public System2UnavailableException(HttpStatus httpStatus, String errorCode, String message) {
        super(message);
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
