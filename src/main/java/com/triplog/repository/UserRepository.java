package com.triplog.repository;

import com.triplog.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    // 이메일로 사용자 찾기
    Optional<User> findByEmail(String email);

    // 이메일 + provider로 사용자 존재 여부 확인
    boolean existsByEmailAndProvider(String email, String provider);

    // 이메일 + provider로 사용자 찾기
    Optional<User> findByEmailAndProvider(String email, String provider);
}