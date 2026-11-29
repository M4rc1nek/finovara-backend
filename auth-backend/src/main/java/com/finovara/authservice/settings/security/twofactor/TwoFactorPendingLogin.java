package com.finovara.authservice.settings.security.twofactor;

import com.finovara.authservice.settings.security.twofactor.cookie.TokenDelivery;

public record PendingLogin(Long userId, String sourceEvent, TokenDelivery tokenDelivery) {
}
