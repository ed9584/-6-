package com.example.school_complaint_backend.controller;

import com.example.school_complaint_backend.entity.ComplaintImage;
import com.example.school_complaint_backend.repository.ComplaintImageRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@RestController
@RequestMapping("/api/images")
public class ComplaintImageController {

    private final ComplaintImageRepository complaintImageRepository;

    @Value("${file.upload-dir}")
    private String uploadDir;

    public ComplaintImageController(ComplaintImageRepository complaintImageRepository) {
        this.complaintImageRepository = complaintImageRepository;
    }

    // 이미지 ID로 실제 파일 반환
    @GetMapping("/{imageId}")
    public ResponseEntity<Resource> getImage(@PathVariable("imageId") Long imageId) {
        ComplaintImage image = complaintImageRepository.findById(imageId).orElse(null);
        if (image == null) {
            return ResponseEntity.notFound().build();
        }

        try {
            Path filePath = Paths.get(image.getFilePath());
            if (!Files.exists(filePath)) {
                filePath = Paths.get(uploadDir).resolve(image.getStoredFileName()).normalize();
            }

            Resource resource = new UrlResource(filePath.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                return ResponseEntity.notFound().build();
            }

            String contentType = image.getContentType();
            MediaType mediaType = (contentType != null && !contentType.isBlank())
                    ? MediaType.parseMediaType(contentType)
                    : MediaType.APPLICATION_OCTET_STREAM;

            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .body(resource);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }
}
