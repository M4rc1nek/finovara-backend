package com.finovara.securitymonitoring.accountchange.repository;

import com.finovara.securitymonitoring.accountchange.model.AccountChangeProfile;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AccountChangeProfileRepository extends JpaRepository<AccountChangeProfile, Long> {
    boolean existsByUserId(Long userId);

    @Query("SELECT ac FROM AccountChangeProfile ac WHERE ac.userId = :userId")
    Optional<AccountChangeProfile> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("SELECT ac FROM AccountChangeProfile ac WHERE ac.userId = :userId")
    Optional<AccountChangeProfile> findByUserIdForUpdate(Long userId);

}
