package com.cliuno.api.support;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import javax.crypto.SecretKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    private final SecretKey accessKey;
    private final SecretKey refreshKey;

    public JwtService(
            @Value("${cliuno.jwt.secret}") String secret,
            @Value("${cliuno.jwt.refresh-secret}") String refreshSecret) {
        this.accessKey = key("JWT_SECRET_KEY", secret);
        this.refreshKey = key("REFRESH_JWT_SECRET_KEY", refreshSecret);
    }

    // Random per process when unset, so there is no public default to sign tokens with.
    private static SecretKey key(String name, String secret) {
        if (secret.isBlank()) {
            log.warn("{} is not set; using a random one until restart", name);
            return Jwts.SIG.HS256.key().build();
        }
        return Keys.hmacShaKeyFor(pad(secret));
    }

    private static byte[] pad(String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length >= 32) {
            return bytes;
        }
        byte[] padded = new byte[32];
        System.arraycopy(bytes, 0, padded, 0, bytes.length);
        return padded;
    }

    public String sign(Long userId, long ttlMillis, boolean refresh) {
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + ttlMillis))
                .signWith(refresh ? refreshKey : accessKey)
                .compact();
    }

    public Long verify(String token, boolean refresh) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(refresh ? refreshKey : accessKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return Long.valueOf(claims.getSubject());
        } catch (Exception e) {
            return null;
        }
    }
}
