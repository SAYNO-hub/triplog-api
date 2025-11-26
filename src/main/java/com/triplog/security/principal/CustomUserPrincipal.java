package com.triplog.security.principal;

import com.triplog.domain.auth.model.AuthProvider;
import com.triplog.domain.user.model.User;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CustomUserPrincipal implements UserDetails {

    private Long id;
    private String email;
    private AuthProvider provider;
    private String nickname;

    // deletedAt이 null이면 활성(true), 있으면 비활성(false)
    private boolean enabled;

    // === 팩토리 메서드 ===
    public static CustomUserPrincipal from(User user) {
        return CustomUserPrincipal.builder()
                .id(user.getId())
                .email(user.getEmail())
                .provider(user.getProvider())
                .nickname(user.getNickname())
                .enabled(user.getDeletedAt() == null)
                .build();
    }

    // === UserDetails 구현부 ===
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        // 지금은 모든 로그인 유저를 ROLE_USER 하나로 통일
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Override
    public String getPassword() {
        // JWE + 쿠키 기반 인증이라 여기서는 사용하지 않음
        return null;
    }

    @Override
    public String getUsername() {
        // 시큐리티에서 username 으로 쓸 값 → email 사용
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true; // 계정 만료 정책 없으면 true 고정
    }

    @Override
    public boolean isAccountNonLocked() {
        return true; // 잠금 정책 없으면 true 고정
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true; // 비밀번호 만료 정책 없으면 true 고정
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}