package com.finovara.authservice.settings.account.service.profileimage;

import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.outbox.OutboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProfileImageWriter {

    private final UserManagerService userManagerService;
    private final OutboxService outboxService;

    @Transactional
    public String replace(Long userId, String newImagePath, AccountChangeActivityEvent activity) {
        User user = userManagerService.getUserByIdForUpdateOrThrow(userId);

        String previousImagePath = user.getProfileImagePath();
        user.setProfileImagePath(newImagePath);

        outboxService.save("User", userId.toString(), "account.changed", activity);
        return previousImagePath;
    }

    @Transactional
    public String reset(Long userId, String defaultImagePath, AccountChangeActivityEvent activity) {
        User user = userManagerService.getUserByIdForUpdateOrThrow(userId);
        String currentImagePath = user.getProfileImagePath();

        if (currentImagePath == null || currentImagePath.contains(ProfileImageStorage.DEFAULT_PROFILE_IMAGE_FILENAME)) {
            throw new InvalidInputException("Profile image does not exist or is already default");
        }

        user.setProfileImagePath(defaultImagePath);

        outboxService.save("User", userId.toString(), "account.changed", activity);
        return currentImagePath;
    }
}
