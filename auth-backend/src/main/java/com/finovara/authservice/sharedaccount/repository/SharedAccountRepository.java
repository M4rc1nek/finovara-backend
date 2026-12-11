package com.finovara.authservice.sharedaccount.repository;

import com.finovara.authservice.sharedaccount.model.SharedAccount;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SharedAccountRepository extends JpaRepository<SharedAccount, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("SELECT sa FROM SharedAccount sa WHERE sa.id = :accountId")
    Optional<SharedAccount> findByIdForUpdate(Long accountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("SELECT sa FROM SharedAccount sa JOIN sa.members m WHERE m.userId = :userId")
    Optional<SharedAccount> findByMemberUserIdForUpdate(Long userId);

    @Query("SELECT sa FROM SharedAccount sa JOIN sa.members m WHERE sa.id = :accountId AND m.userId = :userId")
    Optional<SharedAccount> findByIdAndUserId(Long accountId, Long userId);
}
