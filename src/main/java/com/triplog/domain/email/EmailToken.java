package com.triplog.domain.email;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

import static lombok.AccessLevel.PROTECTED;

@Getter
@NoArgsConstructor(access = PROTECTED) // JPA용 기본 생성자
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

    @Column(nullable = false, length = 255)
    private String email;

    @Column(nullable = false, unique = true, length = 128)
    private String token;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Purpose purpose;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private boolean used = false;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    // 실제로 값 채울 때 쓰는 private 생성자
    private EmailToken(String email,
                       String token,
                       Purpose purpose,
                       LocalDateTime expiresAt) {
        this.email = email;
        this.token = token;
        this.purpose = purpose;
        this.expiresAt = expiresAt;
        this.createdAt = LocalDateTime.now();
        this.used = false;
    }

    // === 팩토리 메서드 ===
    public static EmailToken create(String email,
                                    String token,
                                    Purpose purpose,
                                    LocalDateTime expiresAt) {
        return new EmailToken(email, token, purpose, expiresAt);
    }

    // === 도메인 로직 ===
    public boolean isExpired() {
        return LocalDateTime.now().isAfter(expiresAt);
    }

    public void markUsed() {
        this.used = true;
    }
}
