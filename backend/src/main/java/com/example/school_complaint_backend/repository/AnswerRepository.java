package com.example.school_complaint_backend.repository;

import com.example.school_complaint_backend.entity.Answer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AnswerRepository extends JpaRepository<Answer, Long> {
    Optional<Answer> findByComplaintId(Long complaintId);
    List<Answer> findAllByComplaintId(Long complaintId);

    void deleteByComplaintId(Long complaintId);
}
