package com.finovara.authservice.settings.account.repository;

import com.finovara.authservice.settings.account.model.AccountSettings;
import com.finovara.authservice.settings.account.dto.EmailChangeCodeData;
import com.finovara.authservice.util.attempts.dto.VerificationCodeData;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AccountSettingsRepository extends JpaRepository<AccountSettings, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("""
            SELECT a FROM User u JOIN u.accountSettings a
            WHERE u.id = :userId
            """)
    Optional<AccountSettings> findByUserIdForUpdate(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("""
            SELECT a FROM User u JOIN u.accountSettings a
            WHERE LOWER(u.email) = LOWER(:email)
            """)
    Optional<AccountSettings> findByUserEmailForUpdate(String email);

    @Query("""
            SELECT new com.finovara.authservice.util.attempts.dto.VerificationCodeData(
                a.resetPasswordCode, a.resetPasswordCodeExpiresAt)
            FROM User u JOIN u.accountSettings a
            WHERE LOWER(u.email) = LOWER(:email)
            """)
    Optional<VerificationCodeData> findPasswordResetCodeByUserEmail(String email);

    @Query("""
            SELECT new com.finovara.authservice.settings.account.dto.EmailChangeCodeData(
                a.emailChangeCode, a.emailChangeCodeExpiresAt, a.pendingEmail)
            FROM User u JOIN u.accountSettings a
            WHERE u.id = :userId
            """)
    Optional<EmailChangeCodeData> findEmailChangeCodeByUserId(Long userId);

    @Query("""
                SELECT a.emailChangeAttempts
                FROM User u JOIN u.accountSettings a
                WHERE u.id = :userId
            """)
    int getEmailChangeAttemptsByUserId(Long userId);

    @Query("""
                SELECT a.passwordResetAttempts
                FROM User u JOIN u.accountSettings a
                WHERE LOWER(u.email) = LOWER(:email)
            """)
    int getPasswordResetAttemptsByUserEmail(String email);
}