package com.finovara.financeservice.sharedaccount.note.service;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.sharedaccount.SharedAccountActivityLogType;
import com.finovara.contracts.sharedaccount.event.activity.SharedAccountActivityLogEvent;
import com.finovara.financeservice.sharedaccount.note.dto.SharedAccountNoteDto;
import com.finovara.financeservice.sharedaccount.note.model.SharedAccountNote;
import com.finovara.financeservice.sharedaccount.note.repository.SharedAccountNoteRepository;
import com.finovara.financeservice.sharedaccount.participants.SharedAccountParticipantsResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class SharedAccountNoteWriter {

    private final SharedAccountNoteRepository sharedAccountNoteRepository;
    private final OutboxService outboxService;

    @Transactional
    public Long createNote(Long userId, SharedAccountNoteDto dto, SharedAccountParticipantsResponse participants, LocalDateTime createdAt) {
        SharedAccountNote saved = sharedAccountNoteRepository.save(SharedAccountNote.builder()
                .topic(dto.topic())
                .description(dto.description())
                .createdAt(createdAt)
                .ownerId(participants.ownerId())
                .memberId(participants.memberId())
                .createdByUserId(userId)
                .build());

        logActivity(participants, userId, saved.getId(), SharedAccountActivityLogType.NOTE_CREATED);
        return saved.getId();
    }

    @Transactional
    public Long editNote(Long userId, Long noteId, SharedAccountNoteDto dto,
                         SharedAccountParticipantsResponse participants) {
        SharedAccountNote existing = getNoteByIdOrThrow(userId, noteId);
        existing.setTopic(dto.topic());
        existing.setDescription(dto.description());
        logActivity(participants, userId, noteId, SharedAccountActivityLogType.NOTE_EDITED);
        return noteId;
    }

    @Transactional
    public void deleteNote(Long userId, Long noteId, SharedAccountParticipantsResponse participants) {
        SharedAccountNote note = getNoteByIdOrThrow(userId, noteId);
        sharedAccountNoteRepository.delete(note);
        logActivity(participants, userId, noteId, SharedAccountActivityLogType.NOTE_DELETED);
    }

    private SharedAccountNote getNoteByIdOrThrow(Long userId, Long noteId) {
        return sharedAccountNoteRepository.findByIdAndOwnerIdOrMemberId(noteId, userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Note not found"));
    }

    private void logActivity(SharedAccountParticipantsResponse participants, Long userId, Long noteId,
                             SharedAccountActivityLogType type) {
        outboxService.save("SharedAccountNote", noteId.toString(), "shared-account.activity",
                new SharedAccountActivityLogEvent(participants.ownerId(), participants.memberId(), userId, noteId,
                        type, LocalDateTime.now()));
    }
}
