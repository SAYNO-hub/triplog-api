package com.triplog.domain.user.model;

import com.triplog.domain.auth.model.AuthProvider;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

import static jakarta.persistence.GenerationType.IDENTITY;
import static lombok.AccessLevel.PROTECTED;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor(access = PROTECTED)
@Entity
@Table(name = "users",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"provider", "email"})
        }
)
public class User {

    @Id
    @GeneratedValue(strategy = IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String email;

    @Column(length = 255)
    private String password; // 소셜 로그인은 null 가능

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AuthProvider provider;

    @Column(length = 50)
    private String nickname;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Column(nullable = false)
    private boolean emailVerified = false;  // 기본 false

    private LocalDateTime deletedAt; // null이면 활성 계정

    // === 팩토리 메서드 ===
    public static User createLocalUser(String email,
                                       String encodedPassword,
                                       String nickname) {
        return User.builder()
                .email(email)
                .password(encodedPassword)
                .nickname(nickname)
                .provider(AuthProvider.LOCAL)
                .build();
    }

    public static User createSocialUser(String email,
                                        String nickname,
                                        AuthProvider provider) {
        return User.builder()
                .email(email)
                .password(null)  // 소셜은 패스워드 없음
                .nickname(nickname)
                .provider(provider)
                .build();
    }

    // === 도메인 메서드 ===
    public void updateNickname(String nickname) {
        this.nickname = nickname;
    }

    public void updatePassword(String encodedPassword) {
        this.password = encodedPassword;
    }

    public void markEmailVerified() {
        this.emailVerified = true;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public void delete() {
        this.deletedAt = LocalDateTime.now();
    }

    public void restoreAsLocalUser(String encodedPassword, String nickname) {
        this.password = encodedPassword;
        this.nickname = nickname;
        this.provider = AuthProvider.LOCAL;
        this.deletedAt = null;          // 소프트 삭제 해제
        this.emailVerified = false;     // 이메일 인증 상태 초기화
    }
}
