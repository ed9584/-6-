package com.example.school_complaint_backend.security;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.Locale;

/**
 * 업로드 파일을 저장하기 전에 이미지 형식과 크기 제한을 확인하는 검증기입니다.
 */
@Component
public class ImageUploadValidator {

    // 요청 파일 크기와 이미지 해상도 상한으로 저장 공간·이미지 처리 부하를 제한합니다.
    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final long MAX_IMAGE_PIXELS = 40_000_000L;

    /**
     * 파일 내용으로 이미지 형식을 판별하고 저장에 사용할 표준 MIME 타입과 확장자를 반환합니다.
     * 검증에 실패하면 HTTP 400 오류를 발생시킵니다.
     */
    public ValidatedImage validate(MultipartFile file) {
        // 빈 파일과 크기 초과 파일은 이미지 파싱 전에 거부합니다.
        if (file == null || file.isEmpty()) {
            throw invalidImage("빈 파일은 업로드할 수 없습니다.");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw invalidImage("사진은 5MB 이하만 업로드할 수 있습니다.");
        }

        try (InputStream input = file.getInputStream();
             ImageInputStream imageInput = ImageIO.createImageInputStream(input)) {
            if (imageInput == null) {
                throw invalidImage("유효한 JPG 또는 PNG 이미지가 아닙니다.");
            }

            // 파일명이나 요청 헤더 대신 ImageIO가 파일 내용에서 감지한 형식을 사용합니다.
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) {
                throw invalidImage("유효한 JPG 또는 PNG 이미지가 아닙니다.");
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(imageInput, true, true);

                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                String contentType;
                String extension;
                if (format.equals("jpeg") || format.equals("jpg")) {
                    contentType = "image/jpeg";
                    extension = ".jpg";
                } else if (format.equals("png")) {
                    contentType = "image/png";
                    extension = ".png";
                } else {
                    throw invalidImage("JPG 또는 PNG 이미지만 업로드할 수 있습니다.");
                }

                // 헤더에서 이미지 크기를 확인해 비정상적으로 큰 이미지 처리를 제한합니다.
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 ||
                        (long) width * height > MAX_IMAGE_PIXELS) {
                    throw invalidImage("이미지 해상도가 허용 범위를 초과합니다.");
                }

                // 클라이언트가 보낸 Content-Type이 있을 때 실제 감지된 형식과 비교합니다.
                String declaredType = file.getContentType();
                if (declaredType != null && !declaredType.isBlank() &&
                        !contentType.equalsIgnoreCase(declaredType)) {
                    throw invalidImage("파일 형식과 Content-Type이 일치하지 않습니다.");
                }

                return new ValidatedImage(contentType, extension);
            } finally {
                // ImageReader가 내부적으로 확보한 리소스를 정리합니다.
                reader.dispose();
            }
        } catch (IOException exception) {
            throw invalidImage("이미지 파일을 읽을 수 없습니다.", exception);
        }
    }

    /** 검증 실패를 클라이언트 오류(HTTP 400)로 변환합니다. */
    private ResponseStatusException invalidImage(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }

    /** 이미지 읽기 원인을 보존하면서 클라이언트 오류(HTTP 400)로 변환합니다. */
    private ResponseStatusException invalidImage(String reason, IOException cause) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason, cause);
    }

    /** 저장 로직이 검증된 MIME 타입과 확장자를 사용하도록 전달하는 결과 객체입니다. */
    public record ValidatedImage(String contentType, String extension) {
    }
}
