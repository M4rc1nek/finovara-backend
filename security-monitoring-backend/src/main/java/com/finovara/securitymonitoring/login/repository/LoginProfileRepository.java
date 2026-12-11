package com.finovara.securitymonitoring.login.repository;

import com.finovara.securitymonitoring.login.model.LoginProfile;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface LoginProfileRepository extends JpaRepository<LoginProfile, Long> {

    boolean existsByUserId(Long userId);

    Optional<LoginProfile> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("SELECT lp FROM LoginProfile lp WHERE lp.userId = :userId")
    Optional<LoginProfile> findByUserIdForUpdate(Long userId);

}
