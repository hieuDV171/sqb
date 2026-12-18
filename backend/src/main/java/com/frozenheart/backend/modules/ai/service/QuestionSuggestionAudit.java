package com.frozenheart.backend.modules.ai.service;

import com.frozenheart.backend.core.entity.session.Question;
import com.frozenheart.backend.modules.ai.dto.AiRefineResponse;

public interface QuestionSuggestionAudit {
    AiRefineResponse.BtpropAuditDto audit(Question originalQuestion, AiRefineResponse.SuggestedQuestionDto suggested);
}
