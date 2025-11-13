package com.triplog.dto.auth;

import com.triplog.domain.user.User;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class UserResponseDto {
    private Long id;
    private String email;
    private String nickname;
    private String provider;

    public static UserResponseDto from(User u) {
        return new UserResponseDto(u.getId(), u.getEmail(), u.getNickname(), u.getProvider());
    }
}
