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
     * 이메일 기준 사용자 삭제 처리
     * - 사용자를 찾을 수 없으면 USER_NOT_FOUND
     * - 이미 삭제된 계정이면 USER_ALREADY_DELETED
     */
    public void deleteUserByEmail(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("USER_NOT_FOUND"));

        if (user.isDeleted()) {
            throw new IllegalStateException("USER_ALREADY_DELETED");
        }

        user.delete();
    }
}