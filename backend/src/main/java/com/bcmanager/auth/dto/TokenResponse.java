package com.bcmanager.auth.dto;

public record TokenResponse(String accessToken, long expiresInSeconds, MeResponse admin) {
}
