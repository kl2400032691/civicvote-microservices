package com.example.voting;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Map;

public final class JwtTestUtil {

    private static final String SECRET = "civicvote_super_secret_key_for_jwt_signing_2026";
    private static final String WRONG_SECRET = "a_completely_different_secret_key_0123456789";

    private JwtTestUtil() {}

    public static String token(String username, String role) {
        return build(username, role, 3_600_000L, SECRET);
    }

    public static String expiredToken(String username, String role) {
        return build(username, role, -60_000L, SECRET);
    }

    public static String forgedToken(String username, String role) {
        return build(username, role, 3_600_000L, WRONG_SECRET);
    }

    private static String build(String username, String role, long ttlMillis, String secret) {
        return Jwts.builder()
                .setSubject(username)
                .claim("roles", List.of(Map.of("authority", role)))
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + ttlMillis))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();
    }
}
