package com.finovara.authservice.security.oauth2.password;

import com.finovara.authservice.security.oauth2.dto.OAuth2PasswordDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class OAuth2PasswordSetter {
    private final PasswordEncoder passwordEncoder;
    private final OAuth2PasswordWriter writer;

    public void createPassword(Long userId, OAuth2PasswordDto dto) {
        String encodedPassword = passwordEncoder.encode(dto.password());
        writer.createPassword(userId, encodedPassword);
    }
}