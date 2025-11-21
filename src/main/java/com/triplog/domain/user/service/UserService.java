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
    public MyProfileResponseDto getMyProfile(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new EntityNotFoundException("USER_NOT_FOUND"));

        return MyProfileResponseDto.builder()
                .id(user.getId())
                .email(user.getEmail())
                .nickname(user.getNickname())
                .provider(user.getProvider().name())      // enum 이라고 가정
                .emailVerified(user.isEmailVerified())    // boolean getter 가정
                .createdAt(user.getCreatedAt())
                .build();
    }

    @Transactional
    public void updateNickname(String email, String newNickname) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new EntityNotFoundException("USER_NOT_FOUND"));

        user.updateNickname(newNickname);  // 엔티티에 이런 메서드 하나 만들어 두면 깔끔
    }

    /**
     * 이메일 기준 사용자 삭제 처리
     * - 사용자를 찾을 수 없으면 USER_NOT_FOUND
     * - 이미 삭제된 계정이면 USER_ALREADY_DELETED
     */
    @Transactional
    public void deleteUserByEmail(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("USER_NOT_FOUND"));

        if (user.isDeleted()) {
            throw new IllegalStateException("USER_ALREADY_DELETED");
        }

        user.delete();
    }
}