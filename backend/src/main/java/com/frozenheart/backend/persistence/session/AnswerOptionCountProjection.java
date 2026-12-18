package com.frozenheart.backend.persistence.session;

public interface AnswerOptionCountProjection {
    String getOptionKey();

    long getSelectionCount();
}
