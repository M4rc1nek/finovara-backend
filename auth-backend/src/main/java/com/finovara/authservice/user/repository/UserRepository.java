package com.finovara.authservice.user.repository;

import com.finovara.authservice.settings.security.twofactor.dto.TwoFactorStatusDto;
import com.finovara.authservice.settings.security.twofactor.dto.TwoFactorSettingsData;
import com.finovara.authservice.settings.security.twofactor.dto.TwoFactorLoginUserDto;
import com.finovara.authservice.user.dto.UserCredentialsDto;
import com.finovara.authservice.util.user.UserIdentityDto;
import com.finovara.authservice.user.model.OAuthProvider;
import com.finovara.authservice.user.model.User;
import com.finovara.contracts.user.authorization.dto.UserDataDto;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findUserByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :userId")
    Optional<User> findByIdForUpdate(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id IN :userIds ORDER BY u.id")
    List<User> findAllByIdForUpdate(List<Long> userIds);

    @Query("""
            SELECT new com.finovara.authservice.user.dto.UserCredentialsDto(
                   u.id, u.email, u.password, u.passwordSet)
            FROM User u
            WHERE u.email = :email
            """)
    Optional<UserCredentialsDto> findUserCredentialsByEmail(String email);

    @Query("""
            SELECT new com.finovara.authservice.settings.security.twofactor.dto.TwoFactorLoginUserDto(
                   u.id, u.username, u.email, u.profileImagePath, u.passwordSet,
                   COALESCE(s.twoFactorEnabled, false))
            FROM User u
            LEFT JOIN u.securitySettings s
            WHERE u.id = :userId
            """)
    Optional<TwoFactorLoginUserDto> findTwoFactorLoginDataById(Long userId);

    @Query("""
            SELECT new com.finovara.authservice.settings.security.twofactor.dto.TwoFactorStatusDto(
                   s.twoFactorEnabled, s.twoFactorBackupCodes)
            FROM User u
            JOIN u.securitySettings s
            WHERE u.id = :userId
            """)
    Optional<TwoFactorStatusDto> findTwoFactorStatusByUserId(Long userId);

    @Query("""
            SELECT new com.finovara.authservice.settings.security.twofactor.dto.TwoFactorSettingsData(
                   u.id, u.email, s.twoFactorEnabled, s.twoFactorSecret,
                   s.twoFactorPendingSecret, s.twoFactorPendingExpiresAt,
                   s.twoFactorBackupCodes, s.twoFactorFailedAttempts,
                   s.twoFactorLockedUntil, s.twoFactorLastUsedStep, s.version)
            FROM User u
            JOIN u.securitySettings s
            WHERE u.id = :userId
            """)
    Optional<TwoFactorSettingsData> findTwoFactorSettingsByUserId(Long userId);

    @Query("""
            SELECT new com.finovara.authservice.util.user.UserIdentityDto(
                   u.id, u.username, u.email)
            FROM User u
            WHERE u.id = :userId
            """)
    Optional<UserIdentityDto> findUserDataById(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u JOIN FETCH u.securitySettings WHERE u.id = :userId")
    Optional<User> findWithSecuritySettingsByIdForUpdate(Long userId);

    Optional<User> findUserByOauthProviderAndProviderUserId(OAuthProvider oauthProvider, String providerUserId);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByUsernameAndIdNot(String username, Long id);

    boolean existsByEmailAndIdNot(String email, Long id);


    @Query("SELECT COUNT(u) > 0 FROM User u WHERE LOWER(u.username) = LOWER(:username)")
    boolean existsByUsernameIgnoreCase(String username);

    @Query("SELECT COUNT(u) > 0 FROM User u WHERE LOWER(u.email) = LOWER(:email)")
    boolean existsByEmailIgnoreCase(String email);

    @Query("""
            SELECT new com.finovara.contracts.user.authorization.dto.UserDataDto(
                u.id,
                u.username,
                u.email,
                u.profileImagePath
            )
            FROM User u
            WHERE (LOWER(u.username) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(u.email) LIKE LOWER(CONCAT('%', :query, '%')))
            AND u.hasSharedAccount = false
            AND u.id <> :userId
            ORDER BY u.username ASC
            """)
    List<UserDataDto> searchByUsernameOrEmail(String query, Long userId, Pageable pageable);

    @Query("""
                SELECT new com.finovara.contracts.user.authorization.dto.UserDataDto(
                u.id, u.username, u.email, u.profileImagePath
                )
                FROM User u
                WHERE u.id IN :userIds
            """)
    List<UserDataDto> findBasicInfoByIds(List<Long> userIds);

    @Query("SELECT u.username FROM User u WHERE u.id = :userId")
    Optional<String> findUsernameById(Long userId);

    @Query("SELECT u.email FROM User u WHERE u.id = :userId")
    Optional<String> findEmailById(Long userId);

    @Query("SELECT u.id FROM User u")
    List<Long> findAllUserIds();
}