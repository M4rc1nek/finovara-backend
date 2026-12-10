package com.finovara.authservice.util.sharedaccount.member;

import com.finovara.authservice.sharedaccount.model.SharedAccountMember;
import com.finovara.authservice.sharedaccount.repository.SharedAccountMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class SharedAccountMemberManager {
    private final SharedAccountMemberRepository sharedAccountMemberRepository;

    public Optional<SharedAccountMember> findByUserId(Long userId) {
        return sharedAccountMemberRepository.findByUserId(userId);
    }
}
