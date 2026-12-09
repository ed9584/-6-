package com.example.school_complaint_backend.security;

import com.example.school_complaint_backend.entity.Member;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * 로그인한 회원 정보를 JWT 클레임으로 구성하고 서명된 토큰을 발급합니다.
 */
@Service
public class JwtService {

    private final JwtEncoder jwtEncoder;

    @Value("${jwt.expiration}")
    private long expiration;

    public JwtService(JwtEncoder jwtEncoder) {
        this.jwtEncoder = jwtEncoder;
    }

    /**
     * 학번을 subject로, 회원 권한을 role로 넣고 발급·만료 시각을 설정해 HS256 토큰을 만듭니다.
     */
    public String createToken(Member member) {

        Instant now = Instant.now();

        // Resource Server가 인증 주체와 권한을 복원할 때 사용할 클레임을 구성합니다.
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(member.getStudentId())
                .claim("role", member.getRole().name())
                .issuedAt(now)
                .expiresAt(now.plusMillis(expiration))
                .build();

        // SecurityConfig에서 구성한 JwtEncoder가 클레임에 서명해 문자열 토큰을 생성합니다.
        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }
}
