package com.example.school_complaint_backend.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

/**
 * 외부 설정의 Base64URL JWT 비밀키를 검증하고 HS256 서명용 키로 제공합니다.
 */
@Component
public class JwtSecretKeyProvider {

    private final SecretKey secretKey;

    /**
     * 설정값을 디코딩하고 HS256에 필요한 최소 256비트(32바이트)인지 확인합니다.
     * 잘못된 형식이나 길이의 키는 앱 시작 시 명확한 설정 오류로 처리합니다.
     */
    public JwtSecretKeyProvider(@Value("${jwt.secret}") String encodedSecret) {
        byte[] keyBytes;
        try {
            keyBytes = Base64.getUrlDecoder().decode(encodedSecret);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "jwt.secret must be a Base64URL-encoded key.",
                    exception
            );
        }

        // HS256은 최소 256비트 키를 요구하므로 짧은 키로는 시작하지 않습니다.
        if (keyBytes.length < 32) {
            throw new IllegalStateException(
                    "jwt.secret must decode to at least 32 bytes for HS256."
            );
        }

        this.secretKey = new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    /** JWT 발급기와 검증기가 함께 사용할 HMAC-SHA256 키를 반환합니다. */
    public SecretKey secretKey() {
        return secretKey;
    }
}
