package com.frozenheart.backend.modules.ai.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.frozenheart.backend.core.entity.session.Question;
import com.frozenheart.backend.core.entity.session.QuestionOption;
import com.frozenheart.backend.modules.ai.dto.AiRefineResponse;
import com.frozenheart.backend.modules.ai.dto.BtpropSidecarRequest;
import com.frozenheart.backend.modules.ai.dto.BtpropSidecarResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Thuật toán kiểm tra ảo giác BTPROP (Belief Tree Propagation)
 * Kết nối tới Python AISidecar (FastAPI) để dựng cây niềm tin và suy luận xác suất Markov.
 * Dựa trên bài báo khoa học NAACL 2025:
 * "A Probabilistic Framework for LLM Hallucination Detection via Belief Tree Propagation"
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BtpropHallucinationCheckerService implements QuestionSuggestionAudit {

    private final AiSidecarClientService aiSidecarClientService;

    @Override
    public AiRefineResponse.BtpropAuditDto audit(Question originalQuestion, AiRefineResponse.SuggestedQuestionDto suggested) {
        log.info("Running BTPROP Belief Tree Propagation audit for question ID: {}", 
                originalQuestion != null ? originalQuestion.getId() : "null");

        if (suggested == null) {
            return AiRefineResponse.BtpropAuditDto.builder()
                    .isHallucinated(true)
                    .confidenceScore(0.0)
                    .beliefTreeDepth(0)
                    .violations(List.of(AiRefineResponse.ViolationDto.builder()
                            .type("EMPTY_SUGGESTION")
                            .nodeStatement("Phản hồi AI trống")
                            .detail("Không nhận được nội dung gợi ý từ AI")
                            .severity("HIGH")
                            .build()))
                    .build();
        }

        // Nếu AI từ chối sinh câu hỏi (ví dụ người dùng yêu cầu sửa ảnh)
        if (suggested.refusalReason() != null && !suggested.refusalReason().isBlank()) {
            return AiRefineResponse.BtpropAuditDto.builder()
                    .isHallucinated(false)
                    .confidenceScore(1.0)
                    .beliefTreeDepth(0)
                    .violations(List.of())
                    .build();
        }

        // 1. Trích xuất ngữ cảnh Môn học & Chủ đề để truyền vào Dynamic Prompt
        String subject = "Khoa học máy tính";
        String topic = null;
        if (originalQuestion != null) {
            if (originalQuestion.getSession() != null
                    && originalQuestion.getSession().getCourseClass() != null
                    && originalQuestion.getSession().getCourseClass().getSubject() != null) {
                subject = originalQuestion.getSession().getCourseClass().getSubject().getName();
            }
            if (originalQuestion.getTopic() != null) {
                topic = originalQuestion.getTopic().getName();
            }
        }

        // 2. Chuyển đổi danh sách options sang DTO của AISidecar (Hỗ trợ nhiều lựa chọn & nhiều đáp án đúng)
        List<BtpropSidecarRequest.OptionDto> sidecarOptions = new ArrayList<>();
        if (suggested.options() != null) {
            for (QuestionOption opt : suggested.options()) {
                sidecarOptions.add(BtpropSidecarRequest.OptionDto.builder()
                        .key(opt.getKey() != null ? opt.getKey() : "")
                        .text(opt.getText() != null ? opt.getText() : "")
                        .isCorrect(Boolean.TRUE.equals(opt.getIsCorrect()))
                        .mediaUrl(opt.getMediaUrl())
                        .mediaId(opt.getMediaId())
                        .build());
            }
        }

        BtpropSidecarRequest request = BtpropSidecarRequest.builder()
                .subject(subject)
                .topic(topic)
                .content(suggested.content() != null ? suggested.content() : "")
                .options(sidecarOptions)
                .explanation(suggested.explanation() != null ? suggested.explanation() : "")
                .build();

        // 3. Gọi sang AISidecar để thẩm định qua Cây Niềm Tin
        BtpropSidecarResponse response = aiSidecarClientService.auditQuestion(request);

        // Fallback an toàn (Graceful Degradation): Nếu AISidecar gặp lỗi hoặc timeout, không chặn đứng luồng làm việc
        if (response == null || !"complete".equalsIgnoreCase(response.status()) || response.confidenceScore() == null) {
            log.warn("[BTProp] AISidecar phản hồi không sẵn sàng. Fallback sang cảnh báo UNVERIFIED.");
            return fallbackAudit(response);
        }

        return AiRefineResponse.BtpropAuditDto.builder()
                .isHallucinated(response.isHallucinated())
                .confidenceScore(response.confidenceScore())
                .beliefTreeDepth(response.beliefTreeDepth())
                .violations(toViolations(response))
                .build();
    }

    private List<AiRefineResponse.ViolationDto> toViolations(BtpropSidecarResponse response) {
        List<AiRefineResponse.ViolationDto> violations = new ArrayList<>();
        if (response != null && response.violations() != null) {
            for (BtpropSidecarResponse.ViolationDto v : response.violations()) {
                violations.add(AiRefineResponse.ViolationDto.builder()
                        .type(v.type())
                        .nodeStatement(v.nodeStatement())
                        .detail(v.detail())
                        .severity(v.severity())
                        .build());
            }
        }

        return violations;
    }

    private AiRefineResponse.BtpropAuditDto fallbackAudit(BtpropSidecarResponse response) {
        String detail = (response != null && response.issues() != null && !response.issues().isEmpty())
                ? String.join("; ", response.issues())
                : "Không thể kết nối đến AISidecar BTProp hoặc dịch vụ chưa cấu hình API Key. Cần giảng viên tự rà soát.";

        List<AiRefineResponse.ViolationDto> violations = toViolations(response);
        violations.addFirst(AiRefineResponse.ViolationDto.builder()
                .type("UNVERIFIED")
                .nodeStatement("Dịch vụ kiểm chứng chưa hoàn tất")
                .detail(detail)
                .severity("LOW")
                .build());
        return AiRefineResponse.BtpropAuditDto.builder()
                .isHallucinated(false)
                .confidenceScore(0.5)
                .beliefTreeDepth(response != null ? response.beliefTreeDepth() : 0)
                .violations(violations)
                .build();
    }
}
