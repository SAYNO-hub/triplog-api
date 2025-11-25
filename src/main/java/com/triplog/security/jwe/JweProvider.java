package com.triplog.security.jwe;

import com.nimbusds.jose.EncryptionMethod;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWEAlgorithm;
import com.nimbusds.jose.JWEHeader;
import com.nimbusds.jose.crypto.DirectDecrypter;
import com.nimbusds.jose.crypto.DirectEncrypter;
import com.nimbusds.jwt.EncryptedJWT;
import com.nimbusds.jwt.JWTClaimsSet;
import com.triplog.domain.auth.model.AuthProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Date;

@Component
public class JweProvider {

    private final SecretKey secretKey;

    public JweProvider(@Value("${jwt.secret}") String secret) {
        this.secretKey = new SecretKeySpec(secret.getBytes(), "AES");
    }

    public String createToken(Long userId, String email, AuthProvider provider) throws JOSEException {
        Date now = new Date();
        long EXP = 60 * 60 * 1000L; // 1시간

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(String.valueOf(userId))
                .issueTime(new Date())
                .expirationTime(new Date(now.getTime() + EXP))
                .claim("email", email)
                .claim("provider", provider)
                .build();

        JWEHeader header = new JWEHeader(JWEAlgorithm.DIR, EncryptionMethod.A256GCM);
        EncryptedJWT jwt = new EncryptedJWT(header, claims);
        jwt.encrypt(new DirectEncrypter(this.secretKey));
        return jwt.serialize();
    }

    public JWTClaimsSet getClaimsFromToken(String token) throws Exception {
        EncryptedJWT jwt = EncryptedJWT.parse(token);
        jwt.decrypt(new DirectDecrypter(this.secretKey));

        JWTClaimsSet claims = jwt.getJWTClaimsSet();
        if (claims.getExpirationTime().before(new Date())) {
            throw new RuntimeException("TOKEN_EXPIRED");
        }
        return claims;
    }
}
