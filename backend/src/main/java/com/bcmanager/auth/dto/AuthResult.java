package com.bcmanager.auth.dto;

/** What the service hands the controller: the JSON body plus the refresh token that goes into a cookie. */
public record AuthResult(TokenResponse body, String refreshToken) {
}
