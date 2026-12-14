package com.frozenheart.backend.modules.gamification.service;

import com.frozenheart.backend.core.entity.socialinteraction.QuestionErrorReport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

@Component
public class Game5ReportKey {
    private final SecretKeySpec key;

    public Game5ReportKey(@Value("${app.salt}") String salt) {
        key = new SecretKeySpec(salt.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    // Scope the opaque handle to one submission revision, never to a reusable user identity.
    public String of(QuestionErrorReport report) {
        var id = report.getId();
        var data = "game5:" + id.getRatedQuestionId() + ":" + id.getUserId() + ":"
                + report.getUpdatedAt() + ":" + report.getDescription();
        try {
            var mac = Mac.getInstance(key.getAlgorithm());
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
