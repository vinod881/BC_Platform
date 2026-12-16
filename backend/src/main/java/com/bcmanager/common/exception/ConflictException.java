package com.bcmanager.common.exception;

import org.springframework.http.HttpStatus;

/** The request is valid but clashes with existing data, for example a duplicate winner. */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, "CONFLICT", message);
    }
}
