package com.frozenheart.backend.modules.gamification.service;

import com.frozenheart.backend.core.entity.session.Question;
import com.frozenheart.backend.core.entity.session.Session;
import java.util.List;
import java.util.Map;

/** Settle predictions synchronously in the caller's session review transaction. */
public interface SessionPredictionSettlement {
    void onSessionsFinalized(Map<Session, List<Question>> sessions);
}
