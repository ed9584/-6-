package com.example.school_complaint_backend.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ImageUploadValidatorTest {

    private final ImageUploadValidator validator = new ImageUploadValidator();

    @Test
    void acceptsRealPngAndUsesCanonicalExtension() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "images",
                "../../not-an-image.exe",
                "image/png",
                pngBytes()
        );

        ImageUploadValidator.ValidatedImage result = validator.validate(file);

        assertEquals("image/png", result.contentType());
        assertEquals(".png", result.extension());
    }

    @Test
    void rejectsContentTypeThatDoesNotMatchImageData() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "images",
                "photo.jpg",
                "image/jpeg",
                pngBytes()
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> validator.validate(file)
        );

        assertEquals(400, exception.getStatusCode().value());
    }

    @Test
    void rejectsNonImageDataEvenWhenContentTypeClaimsPng() {
        MockMultipartFile file = new MockMultipartFile(
                "images",
                "photo.png",
                "image/png",
                "not an image".getBytes()
        );

        assertThrows(ResponseStatusException.class, () -> validator.validate(file));
    }

    @Test
    void rejectsFilesOverTheSizeLimitBeforeReadingImageData() {
        MockMultipartFile file = new MockMultipartFile(
                "images",
                "large.png",
                "image/png",
                new byte[5 * 1024 * 1024 + 1]
        );

        assertThrows(ResponseStatusException.class, () -> validator.validate(file));
    }

    private byte[] pngBytes() throws IOException {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
