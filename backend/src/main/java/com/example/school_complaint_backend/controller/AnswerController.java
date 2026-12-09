package com.example.school_complaint_backend.controller;

import com.example.school_complaint_backend.entity.Answer;
import com.example.school_complaint_backend.service.AnswerService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/answers")
public class AnswerController {

    private final AnswerService answerService;

    public AnswerController(AnswerService answerService) {
        this.answerService = answerService;
    }

    // 관리자 답변 등록 및 수정
    @PostMapping
    public Answer createOrUpdateAnswer(
            @RequestBody Map<String, Object> body,
            Authentication authentication
    ) {
        Long complaintId = Long.valueOf(body.get("complaintId").toString());
        String content = body.get("content").toString();
        String adminStudentId = (authentication != null) ? authentication.getName() : "admin";

        return answerService.saveOrUpdateAnswer(complaintId, adminStudentId, content);
    }

    // 전체 답변 조회
    @GetMapping
    public List<Answer> getAllAnswers() {
        return answerService.getAllAnswers();
    }

    // 특정 민원의 답변 조회
    @GetMapping("/complaint/{complaintId}")
    public Answer getAnswerByComplaintId(@PathVariable("complaintId") Long complaintId) {
        return answerService.getAnswerByComplaintId(complaintId);
    }
}
