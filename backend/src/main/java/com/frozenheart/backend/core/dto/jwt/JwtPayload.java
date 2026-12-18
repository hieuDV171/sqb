package com.frozenheart.backend.core.dto.jwt;

import lombok.*;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JwtPayload {
    private String username;
    private Long userId;
    private String role;
    private String deviceId;
    private String sessionId;
    private Long sessionEpoch;
    private TokenType tokenType;
    private AccountState accountState;
    private AuthClientType authClientType;
    private Instant issuedAt;
}
