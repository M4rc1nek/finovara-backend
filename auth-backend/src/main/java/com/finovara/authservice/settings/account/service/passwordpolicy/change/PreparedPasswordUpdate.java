package com.finovara.authservice.settings.account.service.passwordpolicy.change;

import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;

public record PreparedPasswordUpdate(
        Long userId,
        String encodedPassword,
        AccountChangeActivityEvent activity
) {
}
