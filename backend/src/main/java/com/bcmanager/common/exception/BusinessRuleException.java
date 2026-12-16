package com.bcmanager.common.exception;

import org.springframework.http.HttpStatus;

/** The request is well formed but breaks a business rule, for example paying a closed BC. */
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "BUSINESS_RULE", message);
    }
}
