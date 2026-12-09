package com.example.school_complaint_backend.security;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtSecretKeyProviderTest {

    @Test
    void acceptsBase64UrlKeyWithAtLeast32Bytes() {
        String encodedKey = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(new byte[32]);

        assertDoesNotThrow(() -> new JwtSecretKeyProvider(encodedKey));
    }

    @Test
    void rejectsKeyShorterThan32Bytes() {
        String encodedKey = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(new byte[31]);

        assertThrows(
                IllegalStateException.class,
                () -> new JwtSecretKeyProvider(encodedKey)
        );
    }

    @Test
    void rejectsInvalidBase64UrlValue() {
        assertThrows(
                IllegalStateException.class,
                () -> new JwtSecretKeyProvider("not a base64url key")
        );
    }
}
