package com.finovara.authservice.security.oauth2.model;

public record OAuth2PendingLogin(Long userId, String sourceEventId) {
}
