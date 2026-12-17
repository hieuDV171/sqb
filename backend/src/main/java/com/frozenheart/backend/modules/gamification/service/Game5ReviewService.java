package com.frozenheart.backend.modules.gamification.service;

import com.frozenheart.backend.core.constant.Point;
import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.dto.jwt.JwtPayload;
import com.frozenheart.backend.core.entity.media.MediaTarget;
import com.frozenheart.backend.core.entity.media.QuestionMedia;
import com.frozenheart.backend.core.entity.notification.*;
import com.frozenheart.backend.core.entity.prediction.PointHistoryReason;
import com.frozenheart.backend.core.entity.prediction.PointHistoryTargetType;
import com.frozenheart.backend.core.entity.session.*;
import com.frozenheart.backend.core.entity.socialinteraction.QuestionErrorReport;
import com.frozenheart.backend.core.entity.socialinteraction.QuestionErrorReport.Status;
import com.frozenheart.backend.core.entity.user.PushNotificationType;
import com.frozenheart.backend.core.entity.user.UserRole;
import com.frozenheart.backend.core.exception.AppException;
import com.frozenheart.backend.modules.gamification.dto.Game5.*;
import com.frozenheart.backend.modules.gamification.dto.ReviewErrorRequest;
import com.frozenheart.backend.modules.gamification.repository.Game5Queue;
import com.frozenheart.backend.modules.gamification.repository.Game5ReviewLedger;
import com.frozenheart.backend.modules.notification.service.NotificationWriter;
import com.frozenheart.backend.modules.session.repository.QuestionErrorReportRepository;
import com.frozenheart.backend.modules.session.repository.QuestionRepository;
import com.frozenheart.backend.modules.session.service.CurrentSemesterService;
import com.frozenheart.backend.modules.user.service.CounterMetricsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class Game5ReviewService {
    private final Game5Queue queue;
    private final QuestionRepository questions;
    private final QuestionErrorReportRepository reports;
    private final Game5ReviewLedger ledger;
    private final Game5ReportKey keys;
    private final CurrentSemesterService semesters;
    private final CounterMetricsService metrics;
    private final NotificationWriter notifications;

    private Long teacherScope() {
        var actor = JwtPayload.getCurrentUserPayload();
        if (UserRole.ADMIN.name().equals(actor.getRole())) return null;
        if (UserRole.LECTURER.name().equals(actor.getRole()) && actor.getUserId() != null) return actor.getUserId();
        throw new AppException(ResponseCode.ACCESS_DENIED);
    }

    public Page<Submission> mine(int page) {
        return queue.mine(JwtPayload.getCurrentUserPayload().getUserId(), page);
    }

    public Counts counts() {
        return queue.counts(teacherScope());
    }

    public Page<Group> groups(Status status, Long classId, String search, int page) {
        return queue.groups(teacherScope(), status, classId, search, page);
    }

    private Question question(long id, Long teacher) {
        return questions.findForErrorReview(id, teacher)
                .orElseThrow(() -> new AppException(ResponseCode.RESOURCE_NOT_FOUND));
    }

    private Status status(QuestionErrorReport report, Game5ReviewLedger.State prior) {
        if (report.getStatus() != null) return report.getStatus();
        return prior.rewarded().contains(report.getId().getUserId()) ? Status.CONFIRMED : Status.PENDING;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Detail detail(long id) {
        Question q = question(id, teacherScope());
        var course = q.getSession().getCourseClass();
        var rows = reports.findAllForQuestion(id);
        if (rows.isEmpty()) throw new AppException(ResponseCode.RESOURCE_NOT_FOUND);
        var prior = ledger.read(id);
        var items = rows.stream().map(r -> new Report(keys.of(r), r.getDescription(), r.getCreatedAt(),
                        r.getUpdatedAt(), status(r, prior), r.getReviewedAt(), r.getReviewNote(),
                        r.isAnswerConflict()))
                .sorted(Comparator.comparing(r -> r.status() != Status.PENDING)).toList();
        var images = q.getOwnedMedias().stream().filter(item -> item.getMediaTarget() == MediaTarget.CONTENT)
                .map(QuestionMedia::getUrl).toList();
        return new Detail(id, course.getSubject().getName(), course.getClassCode(), q.getContent(), images,
                q.getOptions(), q.getExplanation(), q.hasConfirmedError(), items);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void review(long id, ReviewErrorRequest request) {
        Long teacher = teacherScope();
        var prior = ledger.lockAndRead(id);
        var question = question(id, teacher);
        var report = reports.findAllForQuestion(id).stream()
                .filter(r -> keys.of(r).equals(request.reportKey())).findFirst()
                .orElseThrow(() -> new AppException(ResponseCode.REPORT_CONFLICT,
                        "Nội dung báo lỗi đã thay đổi. Vui lòng tải lại trước khi thẩm định."));
        Status decision = request.confirmed() ? Status.CONFIRMED : Status.REJECTED;
        Status current = status(report, prior);
        if (current == decision) return;
        if (current != Status.PENDING) {
            throw new AppException(ResponseCode.REPORT_CONFLICT, "Báo lỗi đã có kết luận.");
        }
        report.setStatus(decision);
        report.setReviewedAt(Instant.now());
        report.setReviewedBy(JwtPayload.getCurrentUserPayload().getUserId());
        report.setReviewNote(request.notes() == null || request.notes().isBlank() ? null : request.notes().strip());
        if (decision != Status.CONFIRMED) return;
        if (report.isAnswerConflict()) {
            if (!question.hasConfirmedError()) {
                // The rejection reason is visible to the author. Keep staff notes in the review queue.
                question.withdrawForError("Đã xác nhận sai sót khi đối chiếu đáp án.");
            }
            return;
        }
        confirm(question, report.getId().getUserId(), prior);
    }

    private void confirm(Question q, long reporter, Game5ReviewLedger.State prior) {
        var session = q.getSession();
        var subject = session.getCourseClass().getSubject();
        var semester = semesters.findCurrentSemester();
        if (!prior.rewarded().contains(reporter)) {
            metrics.awardSecretPoints(reporter, Point.GAME5_REPORT_AWARD.getPoints(),
                    PointHistoryReason.GAME_5_REPORT_ERROR_APPROVED, PointHistoryTargetType.QUESTION,
                    q.getId(), subject, semester);
        }
        if (q.hasConfirmedError()) return;
        q.withdrawForError("Giảng viên đã xác nhận câu hỏi có sai sót.");
        if (prior.questionProcessed() || session.getProposer() == null) return;

        double penalty = Point.GAME5_AUTHOR_PENALTY.getPoints();
        metrics.deductPublicPoints(session.getProposer().getId(), penalty,
                PointHistoryReason.GAME_5_QUESTION_ERROR_PENALTY, PointHistoryTargetType.QUESTION,
                q.getId(), subject, semester);
        var notice = Notification.builder().receiver(session.getProposer())
                .type(NotificationType.QUESTION_ERROR_PENALTY).category(NotificationCategory.ACADEMIC)
                .title("Câu hỏi bị trừ điểm do phát hiện sai sót")
                .body("Câu hỏi của bạn tại môn [" + subject.getName() + "] đã bị trừ "
                        + penalty + " điểm sau khi sai sót được xác nhận.")
                .targetType(NotificationTargetType.QUESTION).targetId(q.getId())
                .targetUrl("/sessions/" + session.getId() + "/practice?questionId=" + q.getId())
                .creadtedAt(Instant.now()).build();
        notifications.createWithPush(new NotificationWriter.PushMessage(notice), PushNotificationType.ACADEMIC);
    }
}
