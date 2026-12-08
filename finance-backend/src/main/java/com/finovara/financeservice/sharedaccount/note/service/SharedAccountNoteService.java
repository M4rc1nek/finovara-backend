package com.finovara.financeservice.sharedaccount.note.service;

import com.finovara.financeservice.sharedaccount.note.dto.SharedAccountNoteDto;
import com.finovara.financeservice.sharedaccount.note.dto.SharedAccountNoteResponse;
import com.finovara.financeservice.sharedaccount.note.model.SharedAccountNote;
import com.finovara.financeservice.sharedaccount.note.repository.SharedAccountNoteRepository;
import com.finovara.financeservice.sharedaccount.participants.SharedAccountParticipantsResponse;
import com.finovara.financeservice.sharedaccount.participants.SharedAccountParticipantsService;
import com.finovara.financeservice.util.sharedaccount.SharedUsernameResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SharedAccountNoteService {

    private final SharedAccountNoteRepository sharedAccountNoteRepository;
    private final SharedAccountParticipantsService sharedAccountParticipantsService;
    private final SharedUsernameResolver usernameResolver;
    private final SharedAccountNoteWriter sharedAccountNoteWriter;

    @Value("${finance.pagination.page-size}")
    private int pageSize;

    public SharedAccountNoteResponse createNote(Long userId, SharedAccountNoteDto dto) {
        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        String createdByUsername = usernameResolver.resolve(List.of(userId)).get(userId);
        Long noteId = sharedAccountNoteWriter.createNote(userId, dto, participants, LocalDateTime.now());
        log.info("Created shared-account note noteId={} userId={}", noteId, userId);
        return new SharedAccountNoteResponse(noteId, userId, createdByUsername);
    }

    public Long editNote(Long userId, Long noteId, SharedAccountNoteDto dto) {
        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        Long updatedNoteId = sharedAccountNoteWriter.editNote(userId, noteId, dto, participants);
        log.info("Updated shared-account note noteId={} userId={}", updatedNoteId, userId);
        return updatedNoteId;
    }

    public List<SharedAccountNoteDto> getNotes(Long userId, int page) {
        List<SharedAccountNote> notes = sharedAccountNoteRepository.findAllByOwnerIdOrMemberId(userId, PageRequest.of(page, pageSize));
        Map<Long, String> usernameById = usernameResolver.resolve(
                notes.stream().map(SharedAccountNote::getCreatedByUserId).collect(Collectors.toSet()));

        return notes.stream()
                .map(note -> new SharedAccountNoteDto(
                        note.getId(),
                        note.getTopic(),
                        note.getDescription(),
                        note.getCreatedAt(),
                        note.getCreatedByUserId(),
                        usernameById.get(note.getCreatedByUserId())))
                .toList();
    }

    public void deleteNote(Long userId, Long noteId) {
        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        sharedAccountNoteWriter.deleteNote(userId, noteId, participants);
        log.info("Deleted shared-account note noteId={} userId={}", noteId, userId);
    }
}
