package com.example.school_complaint_backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.example.school_complaint_backend.security.ImageUploadValidator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class FileStorageService {

    private final Path uploadRoot;
    private final ImageUploadValidator imageUploadValidator;

    public FileStorageService(
            @Value("${file.upload-dir}") String uploadDir,
            ImageUploadValidator imageUploadValidator
    ) {
        this.uploadRoot = Paths.get(uploadDir)
                .toAbsolutePath()
                .normalize();
        this.imageUploadValidator = imageUploadValidator;
    }

    public StoredFile store(MultipartFile file, Long complaintId) {
        ImageUploadValidator.ValidatedImage validatedImage =
                imageUploadValidator.validate(file);

        try {
            Path complaintDirectory = uploadRoot
                    .resolve(String.valueOf(complaintId))
                    .normalize();
            if (!complaintDirectory.startsWith(uploadRoot)) {
                throw new IllegalArgumentException("잘못된 민원 경로입니다.");
            }

            Files.createDirectories(complaintDirectory);

            String originalFileName = file.getOriginalFilename();
            String storedFileName =
                    UUID.randomUUID() + validatedImage.extension();

            Path target = complaintDirectory
                    .resolve(storedFileName)
                    .normalize();
            if (!target.startsWith(complaintDirectory)) {
                throw new IllegalArgumentException("잘못된 파일 경로입니다.");
            }

            file.transferTo(target);

            return new StoredFile(
                    originalFileName == null ? "unknown" : originalFileName,
                    storedFileName,
                    target.toString(),
                    validatedImage.contentType(),
                    file.getSize()
            );

        } catch (IOException e) {
            throw new IllegalStateException(
                    "파일 저장에 실패했습니다.",
                    e
            );
        }
    }

    public record StoredFile(
            String originalFileName,
            String storedFileName,
            String filePath,
            String contentType,
            long fileSize
    ) {
    }
}
