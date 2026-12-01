package com.finovara.authservice.settings.security.twofactor.dto;

public record TwoFactorLoginUserDto(
        Long id,
        String username,
        String email,
        String profileImagePath,
        boolean passwordSet,
        boolean twoFactorEnabled
) {
}
