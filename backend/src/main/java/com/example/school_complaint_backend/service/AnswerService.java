package com.example.school_complaint_backend.service;

import com.example.school_complaint_backend.entity.Answer;
import com.example.school_complaint_backend.repository.AnswerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AnswerService {

    private final AnswerRepository answerRepository;

    public AnswerService(AnswerRepository answerRepository) {
        this.answerRepository = answerRepository;
    }

    @Transactional
    public Answer saveOrUpdateAnswer(Long complaintId, String adminStudentId, String content) {
        return answerRepository.findByComplaintId(complaintId)
                .map(existing -> {
                    existing.updateContent(content);
                    return existing;
                })
                .orElseGet(() -> answerRepository.save(new Answer(complaintId, adminStudentId, content)));
    }

    @Transactional(readOnly = true)
    public List<Answer> getAllAnswers() {
        return answerRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Answer getAnswerByComplaintId(Long complaintId) {
        return answerRepository.findByComplaintId(complaintId).orElse(null);
    }
}
