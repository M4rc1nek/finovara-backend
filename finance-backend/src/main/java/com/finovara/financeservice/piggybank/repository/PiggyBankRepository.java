package com.finovara.financeservice.piggybank.repository;

import com.finovara.financeservice.piggybank.model.PiggyBank;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PiggyBankRepository extends JpaRepository<PiggyBank, Long> {

    @Query("SELECT pb FROM PiggyBank pb WHERE pb.id = :piggyBankId AND pb.userId = :userId AND pb.deletedAt IS NULL")
    Optional<PiggyBank> findByIdAndUserId(Long piggyBankId, Long userId);

    boolean existsByIdAndUserIdAndDeletedAtIsNull(Long piggyBankId, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("SELECT pb FROM PiggyBank pb WHERE pb.id = :piggyBankId AND pb.userId = :userId AND pb.deletedAt IS NULL")
    Optional<PiggyBank> findByIdAndUserIdForUpdate(Long piggyBankId, Long userId);

    @Query("SELECT pb FROM PiggyBank pb WHERE pb.userId = :userId AND pb.deletedAt IS NULL ORDER BY pb.createdAt DESC, pb.id DESC")
    List<PiggyBank> findAllByUserId(Long userId);

    @Query("""
            SELECT pb FROM PiggyBank pb
            LEFT JOIN FETCH pb.settings
            WHERE pb.userId = :userId AND pb.deletedAt IS NULL
            ORDER BY pb.createdAt DESC, pb.id DESC
            """)
    List<PiggyBank> findAllByUserIdWithSettings(Long userId);

    @Query("SELECT pb FROM PiggyBank pb WHERE pb.userId = :userId")
    List<PiggyBank> findAllByUserIdIncludingDeleted(Long userId);

    @Query("SELECT LOWER(pb.name) FROM PiggyBank pb WHERE pb.userId = :userId AND pb.deletedAt IS NULL")
    List<String> findLowerCaseNamesByUserId(Long userId);

    @Query("SELECT COUNT(pb) FROM PiggyBank pb WHERE pb.userId = :userId AND pb.deletedAt IS NULL AND pb.createdAt BETWEEN :startDate AND :endDate")
    long countPiggyBanksByUserIdAndCreatedAtBetween(Long userId, LocalDate from, LocalDate to);

    @Query("""
                SELECT COUNT(p) > 0
                FROM PiggyBank p
                WHERE LOWER(p.name) = LOWER(:name)
                  AND p.userId = :userId
                  AND p.id <> :excludedId
                  AND p.deletedAt IS NULL
            """)
    boolean existsByNameIgnoreCaseExcludingId(Long userId, String name, Long excludedId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("SELECT pb FROM PiggyBank pb WHERE pb.id = :id AND pb.userId = :userId AND pb.deletedAt IS NOT NULL")
    Optional<PiggyBank> findTrashedByIdAndUserIdForUpdate(Long id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("SELECT pb FROM PiggyBank pb WHERE pb.id IN :ids AND pb.deletedAt IS NOT NULL ORDER BY pb.id")
    List<PiggyBank> findAllByIdInAndDeletedAtIsNotNullForUpdate(List<Long> ids);

    @Query("""
            SELECT pb FROM PiggyBank pb
            LEFT JOIN FETCH pb.settings
            LEFT JOIN FETCH pb.goalPlanner
            WHERE pb.id IN :ids
            """)
    List<PiggyBank> findAllByIdInWithSettingsAndGoalPlanner(List<Long> ids);

}
