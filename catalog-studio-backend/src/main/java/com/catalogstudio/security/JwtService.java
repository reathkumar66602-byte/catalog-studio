package com.catalogstudio.security;

import com.catalogstudio.config.CatalogStudioProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final CatalogStudioProperties properties;

    public JwtService(CatalogStudioProperties properties) {
        this.properties = properties;
    }

    public String createAccessToken(AuthUser user) {
        Instant now = Instant.now();
        Instant exp = now.plusSeconds(properties.jwt().accessTokenMinutes() * 60);
        return Jwts.builder()
                .subject(user.email())
                .id(UUID.randomUUID().toString())
                .claims(Map.of(
                        "uid", user.uuid().toString(),
                        "userId", user.id(),
                        "role", user.role()
                ))
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(signingKey())
                .compact();
    }

    /** Short-lived CSRF state for Amazon SP-API OAuth (embeds Catalog Studio user id). */
    public String createAmazonOAuthState(long userId, String sellingPartnerId) {
        Instant now = Instant.now();
        Instant exp = now.plusSeconds(10 * 60);
        var builder = Jwts.builder()
                .subject("amazon-oauth")
                .id(UUID.randomUUID().toString())
                .claim("purpose", "amazon-oauth")
                .claim("userId", userId)
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp));
        if (sellingPartnerId != null && !sellingPartnerId.isBlank()) {
            builder.claim("sellingPartnerId", sellingPartnerId.trim());
        }
        return builder.signWith(signingKey()).compact();
    }

    public long requireAmazonOAuthUserId(String state) {
        Claims claims = parse(state);
        boolean purposeOk = "amazon-oauth".equals(claims.get("purpose", String.class))
                || "amazon-oauth".equals(claims.getSubject());
        if (!purposeOk) {
            throw new IllegalArgumentException("Invalid Amazon OAuth state");
        }
        Object userId = claims.get("userId");
        if (userId instanceof Number n) {
            return n.longValue();
        }
        if (userId != null) {
            return Long.parseLong(String.valueOf(userId));
        }
        throw new IllegalArgumentException("Amazon OAuth state missing userId");
    }

    public String amazonOAuthSellingPartnerId(String state) {
        Claims claims = parse(state);
        String value = claims.get("sellingPartnerId", String.class);
        return value == null || value.isBlank() ? null : value.trim();
    }

    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(signingKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean isValid(String token) {
        try {
            parse(token);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private SecretKey signingKey() {
        byte[] bytes = properties.jwt().secret().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            byte[] padded = new byte[32];
            System.arraycopy(bytes, 0, padded, 0, bytes.length);
            bytes = padded;
        }
        return Keys.hmacShaKeyFor(bytes);
    }
}
