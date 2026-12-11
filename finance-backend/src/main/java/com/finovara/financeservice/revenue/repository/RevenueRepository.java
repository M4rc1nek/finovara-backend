package com.finovara.financeservice.revenue.repository;

import com.finovara.contracts.mainaccount.report.financial.dto.DailyCashDto;
import com.finovara.contracts.mainaccount.report.financial.dto.HighestRevenueDto;
import com.finovara.contracts.util.model.RevenueCategory;
import com.finovara.financeservice.internal.report.util.dto.RevenueCategorySumDto;
import com.finovara.financeservice.revenue.model.Revenue;
import com.finovara.financeservice.revenue.suggestions.dto.RevenueSuggestionDto;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface RevenueRepository extends JpaRepository<Revenue, Long> {

    Optional<Revenue> findByIdAndUserIdAndDeletedAtIsNull(Long revenueId, Long userId);

    @Query("SELECT r FROM Revenue r WHERE r.userId = :userId AND r.deletedAt IS NULL ORDER BY r.createdAt DESC, r.id DESC")
    List<Revenue> findAllByUserId(Long userId, Pageable pageable);

    @Query("SELECT r From Revenue r WHERE r.userId = :userId AND r.deletedAt IS NULL AND r.createdAt BETWEEN :from AND :to AND r.category = :category ORDER BY r.createdAt DESC, r.id DESC")
    List<Revenue> findAllByUserIdAndCreatedAtBetweenAndCategory(Long userId, LocalDate from, LocalDate to, RevenueCategory category, Pageable pageable);

    @Query("SELECT SUM(r.amount) FROM Revenue r WHERE r.userId = :userId AND r.deletedAt IS NULL AND r.createdAt >= :from AND r.createdAt <= :to")
    Optional<BigDecimal> sumRevenuesByUserAndDateRange(Long userId, LocalDate from, LocalDate to);

    @Query("SELECT r FROM Revenue r WHERE r.userId = :userId AND r.deletedAt IS NULL AND r.createdAt BETWEEN :from AND :to ORDER BY r.amount DESC")
    List<Revenue> findTopRevenuesByUserIdAndPeriod(Long userId, LocalDate from, LocalDate to, Pageable pageable);

    @Query("""
        SELECT r FROM Revenue r
        WHERE r.userId = :userId
          AND r.deletedAt IS NULL
          AND (COALESCE(:category, r.category) = r.category)
          AND (COALESCE(:amount, r.amount) = r.amount)
          AND (COALESCE(:createdAt, r.createdAt) = r.createdAt)
          AND (COALESCE(:query, '') = '' OR LOWER(r.description) LIKE LOWER(CONCAT('%', :query, '%')))
        ORDER BY r.createdAt DESC
        """)
    List<Revenue> findFilteredRevenues(Long userId, RevenueCategory category, BigDecimal amount, LocalDate createdAt, String query, Pageable pageable);

    @Query("""
            SELECT new com.finovara.financeservice.revenue.suggestions.dto.RevenueSuggestionDto(
                r.category,
                r.amount
            )
            FROM Revenue r
            WHERE r.userId = :userId
              AND r.deletedAt IS NULL
            ORDER BY r.createdAt DESC, r.id DESC
            """)
    List<RevenueSuggestionDto> findLatestRevenuePairsByUserId(Long userId, Pageable pageable);

    @Query("""
            SELECT r.category
            FROM Revenue r
            WHERE r.userId = :userId AND r.deletedAt IS NULL AND r.createdAt BETWEEN :from AND :to
            GROUP BY r.category
            ORDER BY SUM(r.amount) DESC
            """)
    List<RevenueCategory> findTopRevenueCategoriesByUserIdAndPeriod(Long userId, LocalDate from, LocalDate to, Pageable pageable);

    @Query("""
             SELECT NEW com.finovara.contracts.mainaccount.report.financial.dto.HighestRevenueDto(
             r.category,
             r.amount
            )
            FROM Revenue r WHERE r.userId = :userId AND r.deletedAt IS NULL AND r.createdAt BETWEEN :from AND :to ORDER BY r.amount DESC
            """)
    List<HighestRevenueDto> findHighestRevenuesByUserIdAndPeriod(Long userId, LocalDate from, LocalDate to, Pageable pageable);

    @Query("""
                SELECT new com.finovara.contracts.mainaccount.report.financial.dto.DailyCashDto(
                    r.createdAt,
                    SUM(r.amount)
                )
                FROM Revenue r
                WHERE r.userId = :userId AND r.deletedAt IS NULL
                GROUP BY r.createdAt
            """)
    List<DailyCashDto> sumRevenuesGroupedByDate(Long userId);

    @Query("""
            SELECT new com.finovara.financeservice.internal.report.util.dto.RevenueCategorySumDto(r.category, SUM(r.amount))
            FROM Revenue r
            WHERE r.userId = :userId AND r.deletedAt IS NULL AND r.createdAt BETWEEN :from AND :to
            GROUP BY r.category
            """)
    List<RevenueCategorySumDto> sumRevenuesGroupedByCategory(Long userId, LocalDate from, LocalDate to);

    @Query("SELECT MAX(r.createdAt) FROM Revenue r WHERE r.userId = :userId AND r.deletedAt IS NULL")
    Optional<LocalDate> findLatestRevenueDateByUserId(Long userId);

    @Query("""
                SELECT new com.finovara.contracts.mainaccount.report.financial.dto.DailyCashDto(
                    r.createdAt,
                    CAST(AVG(r.amount) AS BigDecimal)
                )
                FROM Revenue r
                WHERE r.userId = :userId AND r.deletedAt IS NULL
                GROUP BY r.createdAt
            """)
    List<DailyCashDto> avgRevenuesGroupedByDate(Long userId);

    List<Revenue> findAllByUserId(Long userId);

    @Query("SELECT DISTINCT r.userId FROM Revenue r WHERE r.deletedAt IS NULL")
    List<Long> findUserIdsWithActiveRevenues();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("SELECT r FROM Revenue r WHERE r.userId IN :userIds AND r.deletedAt IS NULL ORDER BY r.userId, r.id")
    List<Revenue> findAllActiveByUserIdInForUpdate(List<Long> userIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("SELECT r FROM Revenue r WHERE r.id = :id AND r.userId = :userId AND r.deletedAt IS NOT NULL")
    Optional<Revenue> findTrashedByIdAndUserIdForUpdate(Long id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("SELECT revenue FROM Revenue revenue WHERE revenue.id IN :ids AND revenue.deletedAt IS NOT NULL ORDER BY revenue.id")
    List<Revenue> findAllByIdInAndDeletedAtIsNotNullForUpdate(List<Long> ids);
}
