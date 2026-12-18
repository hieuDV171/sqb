package com.frozenheart.backend.modules.session.controller;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Operation;
import com.frozenheart.backend.core.dto.GlobalResponse;
import com.frozenheart.backend.core.entity.socialinteraction.QuestionErrorReport.Status;
import com.frozenheart.backend.core.dto.gamification.Game5.*;
import com.frozenheart.backend.modules.gamification.dto.ReviewErrorRequest;
import com.frozenheart.backend.modules.session.service.Game5ReviewService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/games/error-reports")
public class Game5Controller {
    private final Game5ReviewService service;

    @Operation(summary = "Xem các báo lỗi của tôi",
            description = "Liệt kê các phiếu Thợ săn lỗi của người dùng hiện tại và cho biết phiếu đã được xử lý hay chưa.")
    @GetMapping("/mine")
    public GlobalResponse<Page<Submission>> mine(
            @Parameter(description = "Số trang tính từ 0", example = "0") @RequestParam(defaultValue = "0") @Min(0) int page) {
        return GlobalResponse.success(service.mine(page));
    }

    @Operation(summary = "Đếm phiếu theo trạng thái",
            description = "Thống kê các phiếu trong phạm vi người xét duyệt được phép truy cập.")
    @GetMapping("/counts")
    public GlobalResponse<Counts> counts() {
        return GlobalResponse.success(service.counts());
    }

    @Operation(summary = "Tra cứu câu hỏi được báo lỗi",
            description = "Gom các phiếu theo câu hỏi và lọc theo trạng thái, lớp học phần hoặc từ khóa.")
    @GetMapping
    public GlobalResponse<Page<Group>> groups(
            @Parameter(description = "Trạng thái xét duyệt", example = "PENDING") @RequestParam(defaultValue = "PENDING") Status status,
            @Parameter(description = "ID lớp học phần", example = "12") @RequestParam(name = "class_id", required = false) Long classId,
            @Parameter(description = "Từ khóa lọc câu hỏi", example = "khóa chính") @RequestParam(defaultValue = "") @Size(max = 150) String q,
            @Parameter(description = "Số trang tính từ 0", example = "0") @RequestParam(defaultValue = "0") @Min(0) int page) {
        return GlobalResponse.success(service.groups(status, classId, q, page));
    }

    @Operation(summary = "Xem nội dung câu hỏi và các phiếu",
            description = "Trả về thông tin để người xét duyệt đối chiếu đáp án với từng phản ánh.")
    @GetMapping("/{questionId}")
    public GlobalResponse<Detail> detail(
            @Parameter(description = "ID câu hỏi", example = "42") @PathVariable long questionId) {
        return GlobalResponse.success(service.detail(questionId));
    }

    @Operation(summary = "Xử lý phiếu báo lỗi",
            description = "Ghi nhận quyết định cho phiếu được xác định bằng mã phiếu của câu hỏi.")
    @PostMapping("/{questionId}/review")
    public GlobalResponse<String> review(
            @Parameter(description = "ID câu hỏi", example = "42") @PathVariable long questionId,
            @Valid @RequestBody ReviewErrorRequest request) {
        service.review(questionId, request);
        return GlobalResponse.success();
    }
}
