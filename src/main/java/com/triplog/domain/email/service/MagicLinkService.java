package com.triplog.domain.email.service;

import com.triplog.domain.email.model.EmailToken;
import com.triplog.domain.email.repository.EmailTokenRepository;
import com.triplog.domain.user.model.User;
import com.triplog.domain.user.repository.UserRepository;
import com.triplog.dto.user.PasswordResetCompleteRequestDto;
import com.triplog.dto.user.PasswordResetLinkRequestDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MagicLinkService {

    private static final int EXPIRE_MINUTES = 15;              // 링크 유효기간 (분)
    private static final int MAX_ACTIVE_TOKENS = 3;            // 동시에 유지 가능한 미사용 토큰 개수

    private final EmailTokenRepository emailTokenRepository;
    private final UserRepository userRepository;
    private final MailService mailService;
    private final PasswordEncoder passwordEncoder;

    // =====================================================================
    // 1. 회원가입 이메일 인증 링크 발송
    // =====================================================================

    @Transactional
    public void sendSignupVerifyLink(String email, String appBaseUrl) {
        long activeCount = emailTokenRepository
                .countByEmailAndPurposeAndUsedIsFalse(email, EmailToken.Purpose.SIGNUP_VERIFY);

        // 과도한 발송 방지(조용히 무시 → 프론트는 항상 202)
        if (activeCount >= MAX_ACTIVE_TOKENS) {
            log.warn("[SIGNUP_VERIFY] rate-limited email={}", email);
            return;
        }

        String tokenValue = generateTokenValue();
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(EXPIRE_MINUTES);

        EmailToken emailToken = EmailToken.create(
                email,
                tokenValue,
                EmailToken.Purpose.SIGNUP_VERIFY,
                expiresAt
        );
        emailTokenRepository.save(emailToken);

        // 프론트에서 토큰 검증 후 성공 화면(+자동로그인/리다이렉트) 구성
        String redirectPath = "/email/verify"; // 프론트에서 보여줄 완료 페이지
        String url = buildEmailVerificationUrl(appBaseUrl, tokenValue, redirectPath);

        mailService.send(
                email,
                "[TripLog] 이메일 인증 링크",
                "아래 링크를 클릭하여 이메일 인증을 완료하세요 (유효 " + EXPIRE_MINUTES + "분)\n\n" + url
        );
    }

    @Transactional
    public void verifySignupTokenAndMarkUser(String tokenValue) {
        EmailToken emailToken = emailTokenRepository.findByToken(tokenValue)
                .orElseThrow(() -> new IllegalArgumentException("INVALID_TOKEN"));

        if (emailToken.isUsed() || emailToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("TOKEN_EXPIRED_OR_USED");
        }
        if (emailToken.getPurpose() != EmailToken.Purpose.SIGNUP_VERIFY) {
            throw new IllegalArgumentException("WRONG_PURPOSE");
        }

        User user = userRepository.findByEmail(emailToken.getEmail())
                .orElseThrow(() -> new IllegalStateException("USER_NOT_FOUND"));

        user.markEmailVerified();
        emailToken.markUsed();
    }

    // =====================================================================
    // 2. 비밀번호 재설정(비로그인)
    // =====================================================================

    @Transactional
    public void sendPasswordResetLink(PasswordResetLinkRequestDto request, String appBaseUrl) {
        Optional<User> targetUser = userRepository.findByEmail(request.getEmail());
        if (targetUser.isEmpty()) {
            // 계정 유추 방지: 존재하지 않아도 202로 끝
            return;
        }

        long activeCount = emailTokenRepository.countByEmailAndPurposeAndUsedIsFalse(
                request.getEmail(),
                EmailToken.Purpose.PASSWORD_RESET
        );
        if (activeCount >= MAX_ACTIVE_TOKENS) {
            return;
        }

        String tokenValue = generateTokenValue();
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(EXPIRE_MINUTES);

        EmailToken emailToken = EmailToken.create(
                request.getEmail(),
                tokenValue,
                EmailToken.Purpose.PASSWORD_RESET,
                expiresAt
        );
        emailTokenRepository.save(emailToken);

        String redirectPath = (request.getRedirect() == null || request.getRedirect().isBlank())
                ? "/password/reset"
                : request.getRedirect();

        String url = buildPasswordResetVerifyUrl(appBaseUrl, tokenValue, redirectPath);

        mailService.send(
                request.getEmail(),
                "[TripLog] 비밀번호 재설정 링크",
                "아래 링크를 클릭하여 비밀번호를 재설정하세요 (유효 " + EXPIRE_MINUTES + "분)\n\n" + url
        );
    }

    @Transactional(readOnly = true)
    public boolean verifyToken(String tokenValue) {
        return emailTokenRepository.findByToken(tokenValue)
                .filter(token -> !token.isExpired())
                .filter(token -> !token.isUsed())
                .isPresent();
    }

    @Transactional
    public void completePasswordReset(PasswordResetCompleteRequestDto request) {
        EmailToken emailToken = emailTokenRepository.findByToken(request.getToken())
                .orElseThrow(() -> new IllegalArgumentException("INVALID_TOKEN"));

        if (emailToken.isExpired()) {
            throw new IllegalArgumentException("TOKEN_EXPIRED");
        }
        if (emailToken.isUsed()) {
            throw new IllegalArgumentException("TOKEN_ALREADY_USED");
        }

        User user = userRepository.findByEmail(emailToken.getEmail())
                .orElseThrow(() -> new IllegalStateException("USER_NOT_FOUND"));

        user.updatePassword(passwordEncoder.encode(request.getNewPassword()));
        emailToken.markUsed(); // 1회성 사용 처리
    }

    // =====================================================================
    // 3. 비밀번호 변경(로그인 사용자)
    // =====================================================================

    @Transactional
    public void sendPasswordChangeLinkForCurrentUser(String email, String appBaseUrl) {
        User me = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("USER_NOT_FOUND"));

        long activeCount = emailTokenRepository.countByEmailAndPurposeAndUsedIsFalse(
                me.getEmail(),
                EmailToken.Purpose.PASSWORD_CHANGE
        );
        if (activeCount >= MAX_ACTIVE_TOKENS) {
            return;
        }

        String tokenValue = generateTokenValue();
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(EXPIRE_MINUTES);

        EmailToken emailToken = EmailToken.create(
                me.getEmail(),
                tokenValue,
                EmailToken.Purpose.PASSWORD_CHANGE,
                expiresAt
        );
        emailTokenRepository.save(emailToken);

        // 비밀번호 변경 폼 경로(프론트)
        String redirectPath = "/password/change";
        String url = buildPasswordResetVerifyUrl(appBaseUrl, tokenValue, redirectPath);

        mailService.send(
                me.getEmail(),
                "[TripLog] 비밀번호 변경 확인 링크",
                "아래 링크를 클릭하여 비밀번호를 변경하세요 (유효 " + EXPIRE_MINUTES + "분)\n\n" + url
        );
    }

    // =====================================================================
    // 내부 유틸
    // =====================================================================

    private String buildEmailVerificationUrl(String appBaseUrl,
                                             String tokenValue,
                                             String redirectPath) {
        return appBaseUrl
                + "/api/auth/email/verify"
                + "?token=" + urlEncode(tokenValue)
                + "&redirect=" + urlEncode(redirectPath);
    }

    private String buildPasswordResetVerifyUrl(String appBaseUrl,
                                               String tokenValue,
                                               String redirectPath) {
        return appBaseUrl
                + "/api/auth/password-reset/verify-token"
                + "?token=" + urlEncode(tokenValue)
                + "&redirect=" + urlEncode(redirectPath);
    }

    private static String generateTokenValue() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
