package com.frozenheart.backend.modules.gamification.controller;

import com.frozenheart.backend.core.dto.GlobalResponse;
import com.frozenheart.backend.core.entity.socialinteraction.QuestionErrorReport.Status;
import com.frozenheart.backend.modules.gamification.dto.Game5.*;
import com.frozenheart.backend.modules.gamification.dto.ReviewErrorRequest;
import com.frozenheart.backend.modules.gamification.service.Game5ReviewService;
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

    @GetMapping("/mine")
    public GlobalResponse<Page<Submission>> mine(@RequestParam(defaultValue = "0") @Min(0) int page) {
        return GlobalResponse.success(service.mine(page));
    }

    @GetMapping("/counts")
    public GlobalResponse<Counts> counts() {
        return GlobalResponse.success(service.counts());
    }

    @GetMapping
    public GlobalResponse<Page<Group>> groups(
            @RequestParam(defaultValue = "PENDING") Status status,
            @RequestParam(name = "class_id", required = false) Long classId,
            @RequestParam(defaultValue = "") @Size(max = 150) String q,
            @RequestParam(defaultValue = "0") @Min(0) int page) {
        return GlobalResponse.success(service.groups(status, classId, q, page));
    }

    @GetMapping("/{questionId}")
    public GlobalResponse<Detail> detail(@PathVariable long questionId) {
        return GlobalResponse.success(service.detail(questionId));
    }

    @PostMapping("/{questionId}/review")
    public GlobalResponse<String> review(@PathVariable long questionId, @Valid @RequestBody ReviewErrorRequest request) {
        service.review(questionId, request);
        return GlobalResponse.success();
    }
}
