package com.finovara.authservice.settings.security.twofactor;

import com.finovara.authservice.settings.security.twofactor.cookie.TokenDelivery;

public record TwoFactorPendingLogin(Long userId, String sourceEventId, TokenDelivery tokenDelivery) {
}
