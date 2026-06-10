package com.Miproyecto.ZFlow.shared.util;

import com.Miproyecto.ZFlow.auth.domain.model.Rol;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;

/**
 * Issues and validates HS256 JWTs for ZFlow.
 *
 * <p>Two token types share the same signing key but carry different claims:
 * <ul>
 *   <li>{@code access} — short-lived (default 1h), sent on every request.</li>
 *   <li>{@code refresh} — longer-lived (default 7d), used to mint new
 *       access tokens without re-authenticating.</li>
 * </ul>
 *
 * <p>Common claims: {@code sub} (userId), {@code email}, {@code rol}, {@code type}.
 *
 * <p>See: planificacion.md 3.2 (shared/util) and zflow.jwt.* properties in
 * application.yaml.
 */
@Component
@Slf4j
public class JwtUtil {

    private static final String CLAIM_TYPE = "type";
    private static final String CLAIM_EMAIL = "email";
    private static final String CLAIM_ROL = "rol";
    private static final String TYPE_ACCESS = "access";
    private static final String TYPE_REFRESH = "refresh";

    private final String secret;
    private final long accessTtlMs;
    private final long refreshTtlMs;
    private final String issuer;
    private SecretKey key;

    public JwtUtil(
        @Value("${zflow.jwt.secret}") String secret,
        @Value("${zflow.jwt.access-token-ttl-ms}") long accessTtlMs,
        @Value("${zflow.jwt.refresh-token-ttl-ms}") long refreshTtlMs,
        @Value("${zflow.jwt.issuer}") String issuer
    ) {
        this.secret = secret;
        this.accessTtlMs = accessTtlMs;
        this.refreshTtlMs = refreshTtlMs;
        this.issuer = issuer;
    }

    @PostConstruct
    void init() {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                "zflow.jwt.secret must be at least 32 bytes (256 bits) for HS256. "
                    + "Set JWT_SECRET env var to a longer value.");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        log.info("JwtUtil initialised: issuer={}, accessTTL={}ms, refreshTTL={}ms",
            issuer, accessTtlMs, refreshTtlMs);
    }

    // ---- generation ----------------------------------------------------

    public String generateAccessToken(String userId, String email, Rol rol) {
        Instant now = Instant.now();
        return Jwts.builder()
            .subject(userId)
            .issuer(issuer)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusMillis(accessTtlMs)))
            .claims(Map.of(
                CLAIM_TYPE, TYPE_ACCESS,
                CLAIM_EMAIL, email,
                CLAIM_ROL, rol.name()
            ))
            .signWith(key, Jwts.SIG.HS256)
            .compact();
    }

    public String generateRefreshToken(String userId) {
        Instant now = Instant.now();
        return Jwts.builder()
            .subject(userId)
            .issuer(issuer)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusMillis(refreshTtlMs)))
            .claims(Map.of(CLAIM_TYPE, TYPE_REFRESH))
            .signWith(key, Jwts.SIG.HS256)
            .compact();
    }

    // ---- parsing -------------------------------------------------------

    /**
     * Parses, verifies the signature, and returns the claims. Throws
     * {@link ExpiredJwtException} if the token is expired and
     * {@link JwtException} for any other JWT problem (bad signature,
     * malformed, wrong issuer, etc).
     */
    public Claims parseAndValidate(String token) {
        return Jwts.parser()
            .verifyWith(key)
            .requireIssuer(issuer)
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }

    /**
     * Same as {@link #parseAndValidate(String)} but also checks that the
     * {@code type} claim matches {@code expectedType} ("access" or
     * "refresh"). Throws {@link JwtException} on mismatch.
     */
    public Claims parseAndValidate(String token, String expectedType) {
        Claims claims = parseAndValidate(token);
        Object type = claims.get(CLAIM_TYPE);
        if (!expectedType.equals(type)) {
            throw new JwtException(
                "Token type mismatch: expected " + expectedType + ", got " + type);
        }
        return claims;
    }

    // ---- helpers -------------------------------------------------------

    /** Access-token TTL in seconds, useful for the {@code expiresIn} field in responses. */
    public long getAccessTtlSeconds() {
        return accessTtlMs / 1000L;
    }
}
