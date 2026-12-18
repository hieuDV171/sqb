package com.frozenheart.backend.core.security;

import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.dto.jwt.JwtPayload;
import com.frozenheart.backend.core.exception.AppException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@Slf4j
public final class CurrentActor {
    private CurrentActor() {}

    public static JwtPayload getCurrentUserPayload() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !(authentication.getDetails() instanceof JwtPayload)) {
            log.error("[JwtPayLoad]: {}", ResponseCode.ACCESS_DENIED.getMessage());
            throw new AppException(ResponseCode.ACCESS_DENIED);
        }

        return (JwtPayload) authentication.getDetails();
    }

    public static Long getUserId(java.security.Principal principal) {
        JwtPayload payload = fromPrincipal(principal);
        return payload == null ? null : payload.getUserId();
    }

    public static JwtPayload fromPrincipal(java.security.Principal principal) {
        if (principal instanceof Authentication auth && auth.getDetails() instanceof JwtPayload payload) {
            return payload;
        }
        return null;
    }
}
