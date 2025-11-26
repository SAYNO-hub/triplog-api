package com.triplog.domain.user.service;

import com.triplog.domain.user.model.User;
import com.triplog.domain.user.repository.UserRepository;
import com.triplog.dto.user.MyProfileResponseDto;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public MyProfileResponseDto getMyProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("USER_NOT_FOUND"));

        if (user.isDeleted()) {
            throw new IllegalStateException("USER_ALREADY_DELETED");
        }

        return MyProfileResponseDto.builder()
                .id(user.getId())
                .email(user.getEmail())
                .nickname(user.getNickname())
                .provider(user.getProvider().name())
                .emailVerified(user.isEmailVerified())
                .createdAt(user.getCreatedAt())
                .build();
    }

    @Transactional
    public void updateNickname(Long userId, String newNickname) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("USER_NOT_FOUND"));

        if (user.isDeleted()) {
            throw new IllegalStateException("USER_ALREADY_DELETED");
        }

        user.updateNickname(newNickname);
    }

    /**
     * userId 기준 사용자 삭제 처리 (Soft Delete)
     * - 사용자를 찾을 수 없으면 USER_NOT_FOUND
     * - 이미 삭제된 계정이면 USER_ALREADY_DELETED
     */
    @Transactional
    public void deleteUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("USER_NOT_FOUND"));

        if (user.isDeleted()) {
            throw new IllegalStateException("USER_ALREADY_DELETED");
        }

        user.delete();
    }
}