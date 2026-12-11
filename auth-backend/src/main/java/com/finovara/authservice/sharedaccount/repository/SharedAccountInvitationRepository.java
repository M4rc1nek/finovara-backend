package com.finovara.authservice.sharedaccount.repository;

import com.finovara.authservice.sharedaccount.dto.ExpiredInvitationDto;
import com.finovara.authservice.sharedaccount.dto.InvitationResponse;
import com.finovara.authservice.sharedaccount.model.SharedAccountInvitation;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SharedAccountInvitationRepository extends JpaRepository<SharedAccountInvitation, Long> {

    Optional<SharedAccountInvitation> findByIdAndInviteeUserId(Long id, Long inviteeUserId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("SELECT i FROM SharedAccountInvitation i WHERE i.id = :id AND i.inviteeUserId = :inviteeUserId")
    Optional<SharedAccountInvitation> findByIdAndInviteeUserIdForUpdate(Long id, Long inviteeUserId);

    @Query("""
                SELECT i FROM SharedAccountInvitation i 
                WHERE (i.inviterUserId = :userAId AND i.inviteeUserId = :userBId) 
                   OR (i.inviterUserId = :userBId AND i.inviteeUserId = :userAId)
            """)
    Optional<SharedAccountInvitation> findInvitationBetweenUsers(Long userAId, Long userBId);

    @Query("""
                SELECT new com.finovara.authservice.sharedaccount.dto.InvitationResponse(
                    i.id, i.inviterUserId, u.username, i.expiresAt
                )
                FROM SharedAccountInvitation i
                JOIN User u ON u.id = i.inviterUserId
                WHERE i.inviteeUserId = :userId
                ORDER BY i.expiresAt DESC, i.id DESC
            """)
    List<InvitationResponse> findInvitationWithInviterUsername(Long userId, Pageable pageable);

    @Query("SELECT i FROM SharedAccountInvitation i WHERE i.inviterUserId IN :userIds OR i.inviteeUserId IN :userIds")
    List<SharedAccountInvitation> findAllInvolvingUsers(List<Long> userIds);

    @Query("SELECT i FROM SharedAccountInvitation i WHERE i.id IN :ids ORDER BY i.id")
    List<SharedAccountInvitation> findByIds(List<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "4000"))
    @Query("SELECT i FROM SharedAccountInvitation i WHERE i.id IN :ids ORDER BY i.id")
    List<SharedAccountInvitation> findByIdsForUpdate(List<Long> ids);

    @Query("""
            SELECT new com.finovara.authservice.sharedaccount.dto.ExpiredInvitationDto(i.id, i.inviterUserId, u.username)
            FROM SharedAccountInvitation i
            LEFT JOIN User u ON u.id = i.inviteeUserId
            WHERE i.expiresAt < :now
            ORDER BY i.id
            """)
    List<ExpiredInvitationDto> findExpired(LocalDateTime now, Pageable pageable);
}