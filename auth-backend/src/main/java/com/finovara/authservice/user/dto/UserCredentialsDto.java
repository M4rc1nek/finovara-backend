package com.finovara.authservice.user.dto;

public record UserCredentialsDto(Long id, String email, String password, boolean passwordSet) {
}
