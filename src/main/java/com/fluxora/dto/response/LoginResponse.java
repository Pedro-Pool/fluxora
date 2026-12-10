package com.fluxora.dto.response;

public record LoginResponse(
        String token,
        String tokenType,
        long expiresIn
) {
}
