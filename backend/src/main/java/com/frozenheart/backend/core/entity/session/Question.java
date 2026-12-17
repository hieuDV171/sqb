package com.frozenheart.backend.core.entity.session;

import com.frozenheart.backend.core.entity.media.QuestionMedia;
import com.frozenheart.backend.core.entity.socialinteraction.UserAnswer;
import com.frozenheart.backend.core.entity.socialinteraction.UserRating;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.frozenheart.backend.core.constant.EmbeddingConstants;

import java.time.Instant;
import java.util.List;
import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "questions")
public class Question {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    @Version
    @Column(nullable = false)
    private Long version;

    // "Mã môn"_"Mã tác giả"_"question id"
    @Column(comment = "subjectId_authorCode_questionId")
    private String questionCode;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Enumerated(value = EnumType.STRING)
    @Column(length = 20)
    private QuestionDifficulty difficulty;

    // @Type(PgVectorType.class)
    @Column(columnDefinition = "vector(" + EmbeddingConstants.TEXT_EMBEDDING_DIMS + ")")
    @JdbcTypeCode(SqlTypes.VECTOR)
    private float[] textEmbedding;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "JSONB")
    private List<QuestionOption> options;

    @Enumerated(value = EnumType.STRING)
    @Column(length = 50)
    private QuestionStatus status;

    @Enumerated(value = EnumType.STRING)
    @Column(length = 50)
    private QuestionRejectionCode rejectionCode;

    @Column(columnDefinition = "TEXT")
    private String rejectionReason;

    public void withdrawForError(String reason) {
        status = QuestionStatus.REJECTED;
        rejectionCode = QuestionRejectionCode.ERROR_REPORT_CONFIRMED;
        rejectionReason = reason;
    }

    public boolean hasConfirmedError() {
        return status == QuestionStatus.REJECTED && rejectionCode == QuestionRejectionCode.ERROR_REPORT_CONFIRMED;
    }

    @Column(columnDefinition = "TEXT")
    private String explanation;

    private Double confidenceScore;
    private Double avgRating;
    private Integer ratingCount;

    private Integer reactCount;
    private Integer commentCount;

    @Column(nullable = false)
    private Integer displayOrder;

    private boolean llmGenerated;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "JSONB")
    private List<DuplicateWarning> duplicateWarnings;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private DuplicateCheckStatus duplicateCheckStatus;

    private Integer duplicateCheckAttempts;
    private Instant duplicateCheckNextAttemptAt;

    public void queueDuplicateCheck(boolean contentChanged) {
        duplicateWarnings = null;
        duplicateCheckStatus = DuplicateCheckStatus.PENDING;
        duplicateCheckAttempts = null;
        duplicateCheckNextAttemptAt = null;
        if (contentChanged) textEmbedding = null;
    }

    @Column(updatable = false)
    private Instant createdAt;

    private Instant updatedAt;

    // ---------------------------

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "topic_id")
    private Topic topic;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id")
    private Session session;
    // ---------------------------

    @Singular
    @OneToMany(mappedBy = "question")
    private Set<QuestionMedia> ownedMedias;

    @Singular
    @OneToMany(mappedBy = "question")
    private Set<UserAnswer> answeredUsers;

    @Singular
    @OneToMany(mappedBy = "ratedQuestion")
    private Set<UserRating> ratedUsers;

}
