package com.bcmanager.common.exception;

import org.springframework.http.HttpStatus;

/** The request is syntactically fine but a value in it is not acceptable. */
public class BadRequestException extends ApiException {

    public BadRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message);
    }
}
