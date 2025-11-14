package com.triplog.domain.email.repository;

import com.triplog.domain.email.model.EmailToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmailTokenRepository extends JpaRepository<EmailToken, Long> {

    Optional<EmailToken> findByToken(String token);

    long countByEmailAndPurposeAndUsedIsFalse(String email, EmailToken.Purpose purpose);
}
