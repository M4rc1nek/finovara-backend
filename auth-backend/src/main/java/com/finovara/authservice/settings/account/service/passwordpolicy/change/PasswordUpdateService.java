package com.finovara.authservice.settings.account.service.passwordpolicy.change;

import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.AccountChangeActivityType;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

import static com.finovara.contracts.user.clientdata.browser.UserBrowser.getBrowser;
import static com.finovara.contracts.user.clientdata.ip.ClientIp.getClientIpAddress;
import static com.finovara.contracts.user.clientdata.location.UserLocation.getLocationFromIp;

@Service
@RequiredArgsConstructor
public class PasswordUpdateService {

    private final PasswordEncoder passwordEncoder;
    private final PasswordUpdateWriter writer;

    public void updatePassword(Long userId, String newPassword, HttpServletRequest request) {
        writer.update(prepare(userId, newPassword, request));
    }

    public PreparedPasswordUpdate prepare(Long userId, String newPassword, HttpServletRequest request) {
        String encodedPassword = passwordEncoder.encode(newPassword);
        String ipAddress = getClientIpAddress(request);
        AccountChangeActivityEvent activity = new AccountChangeActivityEvent(userId,
                AccountChangeActivityType.PASSWORD_CHANGED, getBrowser(request), ipAddress,
                getLocationFromIp(ipAddress), LocalDateTime.now());
        return new PreparedPasswordUpdate(userId, encodedPassword, activity);
    }
}
