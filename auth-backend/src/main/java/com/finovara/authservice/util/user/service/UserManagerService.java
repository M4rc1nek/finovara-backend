package com.finovara.authservice.util.user.service;

import com.finovara.authservice.util.user.UserIdentityDto;
import com.finovara.authservice.settings.security.twofactor.dto.TwoFactorLoginUserDto;
import com.finovara.contracts.user.authorization.dto.UserDataDto;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.contracts.user.authorization.dto.UserDataResponse;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UserManagerService {

    private final UserRepository userRepository;

    public UserDataResponse getUserData(Long userId) {
        UserIdentityDto data = userRepository.findUserDataById(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("User not found"));
        return new UserDataResponse(data.id(), Optional.ofNullable(data.username()), Optional.ofNullable(data.email()));
    }

    public UserDataDto getUserDataWithProfileImg(Long userId) {
        return userRepository.findBasicInfoByIds(List.of(userId))
                .stream()
                .findFirst()
                .orElseThrow(() -> new RequestedEntityNotFoundException("User not found"));
    }

    public List<UserDataDto> getUserDataByIds(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return List.of();
        }
        return userRepository.findBasicInfoByIds(userIds);
    }

    public List<User> getUsersByIds(List<Long> userIds) {
        return userRepository.findAllById(userIds);
    }

    public List<Long> getAllUserIds() {
        return userRepository.findAllUserIds();
    }

    public User getUserByIdOrThrow(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("User not found"));
    }

    public User getUserByIdForUpdateOrThrow(Long userId) {
        return userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("User not found"));
    }

    public List<User> getUsersByIdsForUpdateOrThrow(List<Long> userIds) {
        List<Long> orderedUserIds = userIds.stream().distinct().sorted().toList();
        if (orderedUserIds.isEmpty()) {
            return List.of();
        }

        List<User> users = userRepository.findAllByIdForUpdate(orderedUserIds);
        if (users.size() != orderedUserIds.size()) {
            throw new RequestedEntityNotFoundException("User not found");
        }
        return users;
    }

    public TwoFactorLoginUserDto getTwoFactorLoginDataByIdOrThrow(Long userId) {
        return userRepository.findTwoFactorLoginDataById(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("User not found"));
    }

    public String getUsernameByIdOrThrow(Long userId) {
        return userRepository.findUsernameById(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("User not found"));
    }

    public String getUserEmailById(Long userId) {
        return userRepository.findEmailById(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("User not found"));
    }
}
