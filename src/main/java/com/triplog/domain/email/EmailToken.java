package com.triplog.domain.email;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor
@Entity
@Table(name = "email_tokens", indexes = {
        @Index(columnList = "token", unique = true),
        @Index(columnList = "email"),
        @Index(columnList = "purpose")
})
public class EmailToken {

    public enum Purpose {
        PASSWORD_RESET, // 비번 재설정(비로그인)
        PASSWORD_CHANGE, // 비번 변경(로그인 사용자 확인용)
        SIGNUP_VERIFY   // 회원가입 이메일 인증
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String email;      // 대상 사용자 이메일
    @Column(nullable = false, unique = true, length = 128)
    private String token; // UUID 등
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Purpose purpose;

    @Column(nullable = false)
    private LocalDateTime expiresAt;
    @Column(nullable = false)
    private boolean used = false;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public EmailToken(String email, String token, Purpose purpose, LocalDateTime expiresAt) {
        this.email = email;
        this.token = token;
        this.purpose = purpose;
        this.expiresAt = expiresAt;
    }

    public boolean isExpired() {
        return LocalDateTime.now().isAfter(expiresAt);
    }

    public void markUsed() {
        this.used = true;
    }
}
