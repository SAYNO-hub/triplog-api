package com.triplog.domain.auth.kakao;

import com.triplog.dto.auth.kakao.KakaoTokenResponseDto;
import com.triplog.dto.auth.kakao.KakaoUserInfoResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

@Component
@RequiredArgsConstructor
public class KakaoOAuthClient {

    private final KakaoOAuthProperties properties;
    private final RestTemplate restTemplate = new RestTemplate();

    public KakaoTokenResponseDto getAccessToken(String authorizationCode, String redirectUri) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("grant_type", "authorization_code");
        body.add("client_id", properties.getClientId());
        body.add("code", authorizationCode);
        body.add("redirect_uri",
                redirectUri != null && !redirectUri.isBlank()
                        ? redirectUri
                        : properties.getRedirectUri());

        HttpEntity<MultiValueMap<String, String>> request =
                new HttpEntity<>(body, headers);

        ResponseEntity<KakaoTokenResponseDto> response =
                restTemplate.postForEntity(properties.getTokenUri(), request, KakaoTokenResponseDto.class);

        if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            throw new IllegalStateException("KAKAO_TOKEN_REQUEST_FAILED");
        }

        return response.getBody();
    }

    public KakaoUserInfoResponseDto getUserInfo(String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);

        HttpEntity<Void> request = new HttpEntity<>(headers);

        ResponseEntity<KakaoUserInfoResponseDto> response =
                restTemplate.exchange(
                        properties.getUserInfoUri(),
                        HttpMethod.GET,
                        request,
                        KakaoUserInfoResponseDto.class
                );

        if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            throw new IllegalStateException("KAKAO_USERINFO_REQUEST_FAILED");
        }

        return response.getBody();
    }
}