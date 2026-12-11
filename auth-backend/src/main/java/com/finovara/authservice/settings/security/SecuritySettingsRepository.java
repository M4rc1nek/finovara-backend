package com.finovara.authservice.settings.security;

import com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationEmailCodeData;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SecuritySettingsRepository extends JpaRepository<SecuritySettings, Long> {

    @Query("SELECT ss FROM User u JOIN u.securitySettings ss WHERE u.id = :userId")
    SecuritySettings findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("""
            SELECT ss FROM SecuritySettings ss
            WHERE ss.id = (SELECT u.securitySettings.id FROM User u WHERE u.id = :userId)
            """)
    Optional<SecuritySettings> findByUserIdForUpdate(Long userId);

    @Query("""
            SELECT new com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationEmailCodeData(
                ss.additionalAuthorizationEmailCode, ss.additionalAuthorizationEmailCodeExpiresAt)
            FROM User u JOIN u.securitySettings ss
            WHERE u.id = :userId
            """)
    Optional<AdditionalAuthorizationEmailCodeData> findAdditionalAuthorizationEmailCodeByUserId(Long userId);

    @Query("""
                SELECT ss.additionalAuthorizationAttempts
                FROM User u JOIN u.securitySettings ss
                WHERE u.id = :userId
            """)
    int getAdditionalAuthorizationAttemptsByUserId(Long userId);
}