package com.frozenheart.backend.persistence.session;

public interface AnswerStatisticsProjection {
    Long getTotalAnswers();

    Long getCorrectAnswers();
}
