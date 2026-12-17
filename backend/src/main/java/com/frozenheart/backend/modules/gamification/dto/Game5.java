package com.frozenheart.backend.modules.gamification.dto;

import com.frozenheart.backend.core.entity.session.QuestionOption;
import com.frozenheart.backend.core.entity.socialinteraction.QuestionErrorReport.Status;
import java.time.Instant;
import java.util.List;

public final class Game5 {
    private Game5() {}

    public record Counts(long pending, long confirmed, long rejected) {}
    public record Page<T>(List<T> items, boolean hasMore) {}
    public record Group(long questionId, String subjectName, String classCode, String content,
                        long reportCount, Instant lastActivity, boolean confirmedError) {}
    public record Report(String reportKey, String description, Instant createdAt, Instant updatedAt,
                         Status status, Instant reviewedAt, String reviewNote, boolean staffRequest) {}
    public record Detail(long questionId, String subjectName, String classCode, String content,
                         List<String> imageUrls, List<QuestionOption> options, String explanation,
                         boolean confirmedError, List<Report> reports) {}
    // Do not expose a per-report verdict or points to the reporter.
    public record Submission(long questionId, long sessionId, String subjectName, String content,
                             String description, Instant submittedAt, boolean reviewed) {}
}
