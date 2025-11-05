package com.triplog.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor
@Entity(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String email;

    @Column(nullable = true)
    private String password;

    @Column(nullable = false)
    private String provider;

    @Column(nullable = true)
    private String nickname;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public User(String email, String password, String provider) {
        this.email = email;
        this.password = password;
        this.provider = provider;
    }

    public void encodePassword(PasswordEncoder passwordEncoder) {
        if (this.password != null) {
            this.password = passwordEncoder.encode(this.password);
        }
    }

    public void updateNickname(String nickname) {
        this.nickname = nickname;
    }
}
