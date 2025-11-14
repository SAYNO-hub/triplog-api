package com.triplog.domain.user.service;

import com.triplog.domain.user.model.User;
import com.triplog.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;

    /**
     * 이메일 기준으로 회원 탈퇴 (soft delete)
     */
    public void deleteUserByEmail(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("USER_NOT_FOUND"));

        if (user.isDeleted()) {
            throw new IllegalStateException("USER_ALREADY_DELETED");
        }

        user.softDelete();   // 실제 삭제 대신 deletedAt 세팅
    }
}