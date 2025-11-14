package com.triplog.domain.email;

import com.triplog.domain.user.User;
import com.triplog.domain.user.UserRepository;
import com.triplog.dto.user.PasswordResetConfirmDto;
import com.triplog.dto.user.PasswordResetRequestDto;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MagicLinkService {

    private final EmailTokenRepository emailTokenRepository;
    private final UserRepository userRepository;
    private final MailService mailService;
    private final PasswordEncoder passwordEncoder;

    private static final int EXPIRE_MINUTES = 15; // 링크 유효기간

    @Transactional
    public void sendSignupVerifyLink(String email, String appBaseUrl) {
        long active = emailTokenRepository.countByEmailAndPurposeAndUsedIsFalse(
                email, EmailToken.Purpose.SIGNUP_VERIFY);

        // 과도한 발송 방지(조용히 무시 → 프론트는 항상 202)
        if (active >= 3) {
            log.warn("[SIGNUP_VERIFY] rate-limited email={}", email);
            return;
        }

        String token = java.util.UUID.randomUUID().toString().replace("-", "");
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(EXPIRE_MINUTES);

        EmailToken t = EmailToken.create(
                email,
                token,
                EmailToken.Purpose.SIGNUP_VERIFY,
                expiresAt
        );
        emailTokenRepository.save(t);
        // 프론트에서 토큰 검증 후 성공 화면(+자동로그인/리다이렉트) 구성
        String redirect = "/email/verify"; // 프론트 경로 예시
        String url = appBaseUrl + "/auth/password/verify?token="
                + urlEnc(token) + "&redirect=" + urlEnc(redirect);

        mailService.send(
                email,
                "[TripLog] 이메일 인증 링크",
                "아래 링크를 클릭하여 이메일 인증을 완료하세요 (유효 " + EXPIRE_MINUTES + "분)\n\n" + url
        );
    }

    @Transactional
    public void verifySignupTokenAndMarkUser(String token) {
        EmailToken t = emailTokenRepository.findByToken(token)
                .orElseThrow(() -> new IllegalArgumentException("INVALID_TOKEN"));

        if (t.isUsed() || t.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("TOKEN_EXPIRED_OR_USED");
        }
        if (t.getPurpose() != EmailToken.Purpose.SIGNUP_VERIFY) {
            throw new IllegalArgumentException("WRONG_PURPOSE");
        }

        User user = userRepository.findByEmail(t.getEmail())
                .orElseThrow(() -> new IllegalStateException("USER_NOT_FOUND"));

        user.markEmailVerified();
        t.markUsed();
    }

    @Transactional
    public void sendPasswordResetLink(PasswordResetRequestDto req, String appBaseUrl) {
        Optional<User> target = userRepository.findByEmail(req.getEmail());
        if (target.isEmpty()) {
            // 계정 유추 방지: 존재하지 않아도 202로 끝
            return;
        }

        long active = emailTokenRepository.countByEmailAndPurposeAndUsedIsFalse(
                req.getEmail(), EmailToken.Purpose.PASSWORD_RESET);
        if (active >= 3) {
            return;
        }

        String token = UUID.randomUUID().toString().replace("-", "");
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(EXPIRE_MINUTES);

        EmailToken emailToken = EmailToken.create(
                req.getEmail(),
                token,
                EmailToken.Purpose.PASSWORD_RESET,
                expiresAt
        );
        emailTokenRepository.save(emailToken);

        String redirect = (req.getRedirect() == null || req.getRedirect().isBlank())
                ? "/password/reset"
                : req.getRedirect();

        String url = appBaseUrl + "/auth/password/verify?token="
                + urlEnc(token) + "&redirect=" + urlEnc(redirect);

        mailService.send(
                req.getEmail(),
                "[TripLog] 비밀번호 재설정 링크",
                "아래 링크를 클릭하여 비밀번호를 재설정하세요 (유효 " + EXPIRE_MINUTES + "분)\n\n" + url
        );
    }

    @Transactional
    public boolean verifyToken(String token) {
        return emailTokenRepository.findByToken(token)
                .filter(t -> !t.isExpired())
                .filter(t -> !t.isUsed())
                .isPresent();
    }

    @Transactional
    public void resetPassword(PasswordResetConfirmDto req) {
        EmailToken t = emailTokenRepository.findByToken(req.getToken())
                .orElseThrow(() -> new IllegalArgumentException("INVALID_TOKEN"));

        if (t.isExpired()) throw new IllegalArgumentException("TOKEN_EXPIRED");
        if (t.isUsed()) throw new IllegalArgumentException("TOKEN_ALREADY_USED");

        User user = userRepository.findByEmail(t.getEmail())
                .orElseThrow(() -> new IllegalStateException("USER_NOT_FOUND"));

        user.updatePassword(passwordEncoder.encode(req.getNewPassword()));
        t.markUsed(); // 1회성 사용 처리
    }

    @Transactional
    public void sendPasswordChangeLinkForCurrentUser(String email, String appBaseUrl) {
        User me = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("USER_NOT_FOUND"));

        long active = emailTokenRepository.countByEmailAndPurposeAndUsedIsFalse(
                me.getEmail(), EmailToken.Purpose.PASSWORD_CHANGE);
        if (active >= 3) {
            return;
        }

        String token = java.util.UUID.randomUUID().toString().replace("-", "");
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(EXPIRE_MINUTES);

        EmailToken t = EmailToken.create(
                me.getEmail(),
                token,
                EmailToken.Purpose.PASSWORD_CHANGE,
                expiresAt
        );
        emailTokenRepository.save(t);

        // 비밀번호 변경 폼 경로(프론트)
        String redirect = "/password/change";
        String url = appBaseUrl + "/auth/password/verify?token="
                + urlEnc(token) + "&redirect=" + urlEnc(redirect);

        mailService.send(
                me.getEmail(),
                "[TripLog] 비밀번호 변경 확인 링크",
                "아래 링크를 클릭하여 비밀번호를 변경하세요 (유효 " + EXPIRE_MINUTES + "분)\n\n" + url
        );
    }

    private static String urlEnc(String v) {
        return URLEncoder.encode(v, StandardCharsets.UTF_8);
    }
}
