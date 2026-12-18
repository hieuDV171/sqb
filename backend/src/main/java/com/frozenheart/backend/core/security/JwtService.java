package com.frozenheart.backend.core.security;

import com.frozenheart.backend.core.dto.jwt.AccountState;
import com.frozenheart.backend.core.dto.jwt.AuthClientType;
import com.frozenheart.backend.core.dto.jwt.TokenType;
import com.frozenheart.backend.core.config.property.JwtProperties;
import com.frozenheart.backend.core.dto.jwt.JwtPayload;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtProperties jwtProperties;

    public long getRefreshTokenExpiration() {
        return jwtProperties.getRefreshTokenExpiration();
    }

    public long getAccessTokenExpiration() {
        return jwtProperties.getAccessTokenExpiration();
    }

    private SecretKey getSignInKey() {
        byte[] keyBytes = Decoders.BASE64.decode(jwtProperties.getSecret());
        return Keys.hmacShaKeyFor(keyBytes);
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSignInKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    // Decode chung cho cả AT và RT (Nếu trường nào không có sẽ nhận null)
    public JwtPayload decodeToken(String token) {
        // Hàm này SẼ NÉM LỖI (Exception) ngay lập tức nếu:
        // 1. Token hết hạn (ExpiredJwtException)
        // 2. Chữ ký bị can thiệp (SignatureException)
        // 3. Chuỗi token bị hỏng (MalformedJwtException)
        Claims claims = extractAllClaims(token);

        return JwtPayload.builder()
                .username(claims.getSubject())
                .role(claims.get("role", String.class))
                .userId(claims.get("userId", Long.class))
                .deviceId(claims.get("deviceId", String.class))
                .sessionId(claims.get("sessionId", String.class))
                .sessionEpoch(claims.get("sessionEpoch", Long.class))
                .tokenType(readEnumClaim(claims, "tokenType", TokenType.class))
                .accountState(readEnumClaim(claims, "accountState", AccountState.class))
                .authClientType(readEnumClaim(claims, "authClientType", AuthClientType.class))
                .issuedAt(claims.getIssuedAt() == null ? null : claims.getIssuedAt().toInstant())
                .build();
    }

    private <E extends Enum<E>> E readEnumClaim(Claims claims, String name, Class<E> enumType) {
        String value = claims.get(name, String.class);
        return value == null ? null : Enum.valueOf(enumType, value);
    }

    private String generateToken(Map<String, Object> extraClaims, String subject, long expiration) {
        return Jwts.builder()
                .claims(extraClaims)
                .id(UUID.randomUUID().toString())
                .subject(subject)
                .issuer(jwtProperties.getIssuer())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(getSignInKey())
                .compact();
    }

    public String generateAccessToken(Map<String, Object> extraClaims, String subject) {
        return generateToken(extraClaims, subject, jwtProperties.getAccessTokenExpiration());
    }

    public String generateOnboardingToken(Map<String, Object> extraClaims, String subject) {
        return generateToken(extraClaims, subject, jwtProperties.getOnboardingTokenExpiration());
    }

    public String generateRefreshToken(String subject, Long userId, String deviceId, String sessionId) {
        return generateRefreshToken(subject, userId, deviceId, sessionId, null);
    }

    public String generateRefreshToken(String subject, Long userId, String deviceId, String sessionId, Long sessionEpoch) {
        return generateRefreshToken(subject, userId, deviceId, sessionId, sessionEpoch, null);
    }

    public String generateRefreshToken(String subject, Long userId, String deviceId, String sessionId,
                                       Long sessionEpoch, AuthClientType clientType) {
        Map<String, Object> extraClaims = new HashMap<>();
        extraClaims.put("tokenType", TokenType.REFRESH.name());
        extraClaims.put("userId", userId);
        extraClaims.put("deviceId", deviceId);
        extraClaims.put("sessionId", sessionId);
        if (clientType != null) extraClaims.put("authClientType", clientType.name());
        if (sessionEpoch != null) extraClaims.put("sessionEpoch", sessionEpoch);
        return generateToken(extraClaims, subject, jwtProperties.getRefreshTokenExpiration());
    }

    public boolean isTokenValid(JwtPayload payload, UserDetails userDetails) {
        return userDetails instanceof CustomUserDetails account
                && account.isAccountNonLocked()
                && Objects.equals(payload.getUsername(), account.getUsername())
                && Objects.equals(payload.getSessionEpoch(), account.user().getSessionEpoch())
                && Objects.equals(payload.getUserId(), account.user().getId());
    }

}
