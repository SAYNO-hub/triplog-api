package com.triplog.domain.email.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

import static jakarta.persistence.GenerationType.IDENTITY;
import static lombok.AccessLevel.PROTECTED;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor(access = PROTECTED)
@Entity
@Table(
        name = "email_tokens",
        indexes = {
                @Index(columnList = "token", unique = true),
                @Index(columnList = "email"),
                @Index(columnList = "purpose")
        }
)
public class EmailToken {

    public enum Purpose {
        PASSWORD_RESET, // 비번 재설정(비로그인)
        PASSWORD_CHANGE, // 비번 변경(로그인 사용자 확인용)
        SIGNUP_VERIFY   // 회원가입 이메일 인증
    }

    @Id
    @GeneratedValue(strategy = IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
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

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // === 팩토리 메서드 ===
    public static EmailToken create(String email,
                                    String token,
                                    Purpose purpose,
                                    LocalDateTime expiresAt) {
        return EmailToken.builder()
                .email(email)
                .token(token)
                .purpose(purpose)
                .expiresAt(expiresAt)
                .used(false)
                .build();
    }

    // === 도메인 로직 ===
    public boolean isExpired() {
        return LocalDateTime.now().isAfter(expiresAt);
    }

    public boolean isUsable() {
        return !used && !isExpired();
    }

    public void markUsed() {
        this.used = true;
    }
}
