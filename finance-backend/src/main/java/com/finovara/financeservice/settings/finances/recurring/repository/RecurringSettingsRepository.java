package com.finovara.financeservice.settings.finances.recurring.repository;

import com.finovara.contracts.util.model.RecurringType;
import com.finovara.financeservice.settings.finances.recurring.model.RecurringSettings;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecurringSettingsRepository extends JpaRepository<RecurringSettings, Long> {

    @Query("SELECT recurringSettings FROM RecurringSettings recurringSettings WHERE recurringSettings.userId = :userId")
    List<RecurringSettings> findAllByUserId(Long userId);

    @Query("""
                SELECT recurringSettings.id FROM RecurringSettings recurringSettings
                WHERE (
                    (
                        recurringSettings.enable = true
                        AND recurringSettings.nextExecutionDate IS NOT NULL
                        AND recurringSettings.nextExecutionDate <= :today
                    )
                    OR recurringSettings.pendingSkippedCount > 0
                )
                  AND recurringSettings.id > :lastProcessedSettingsId
                ORDER BY recurringSettings.id
            """)
    List<Long> findDueSettingsIds(LocalDate today, Long lastProcessedSettingsId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("""
                SELECT recurringSettings FROM RecurringSettings recurringSettings
                WHERE recurringSettings.id = :settingsId
                  AND recurringSettings.enable = true
                  AND recurringSettings.nextExecutionDate IS NOT NULL
                  AND recurringSettings.nextExecutionDate <= :today
            """)
    Optional<RecurringSettings> findDueByIdForUpdateSkipLocked(Long settingsId, LocalDate today);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("SELECT recurringSettings FROM RecurringSettings recurringSettings WHERE recurringSettings.id = :settingsId")
    Optional<RecurringSettings> findByIdForUpdate(Long settingsId);

    Optional<RecurringSettings> findByUserIdAndType(Long userId, RecurringType type);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("""
                SELECT recurringSettings FROM RecurringSettings recurringSettings
                WHERE recurringSettings.userId = :userId AND recurringSettings.type = :type
            """)
    Optional<RecurringSettings> findByUserIdAndTypeForUpdate(Long userId, RecurringType type);

    Optional<RecurringSettings> findByUserIdAndPiggyBankId(Long userId, Long piggyBankId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("""
                SELECT recurringSettings FROM RecurringSettings recurringSettings
                WHERE recurringSettings.userId = :userId AND recurringSettings.piggyBankId = :piggyBankId
            """)
    Optional<RecurringSettings> findByUserIdAndPiggyBankIdForUpdate(Long userId, Long piggyBankId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("""
                SELECT recurringSettings FROM RecurringSettings recurringSettings
                WHERE recurringSettings.piggyBankId IN :piggyBankIds
        ORDER BY recurringSettings.id ASC
    """)
    List<RecurringSettings> findAllByPiggyBankIdInForUpdate(List<Long> piggyBankIds);

    @Query("SELECT recurringSettings FROM RecurringSettings recurringSettings WHERE recurringSettings.enable = true AND recurringSettings.userId = :userId")
    List<RecurringSettings> findAllEnabledByUserId(Long userId);

    List<RecurringSettings> findAllByPiggyBankIdIn(List<Long> piggyBankIds);
}