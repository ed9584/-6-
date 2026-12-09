
package com.example.school_complaint_backend.config;

import org.springframework.http.HttpMethod;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

import org.springframework.security.web.SecurityFilterChain;
import com.example.school_complaint_backend.security.JwtSecretKeyProvider;
import com.example.school_complaint_backend.security.RestAccessDeniedHandler;
import com.example.school_complaint_backend.security.RestAuthenticationEntryPoint;

/**
 * Spring Security 인증 방식, JWT 처리, 요청별 접근 권한과 오류 응답을 구성합니다.
 */
@Configuration
public class SecurityConfig {

    /** 비밀번호 저장·검증에 사용하는 BCrypt 인코더를 등록합니다. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** JwtService가 토큰을 발급할 때 사용할 HS256 JWT 인코더를 등록합니다. */
    @Bean
    public JwtEncoder jwtEncoder(JwtSecretKeyProvider keyProvider) {
        return NimbusJwtEncoder
                .withSecretKey(keyProvider.secretKey())
                .algorithm(MacAlgorithm.HS256)
                .build();
    }

    /** Resource Server가 요청의 JWT 서명을 검증할 때 사용할 디코더를 등록합니다. */
    @Bean
    public JwtDecoder jwtDecoder(JwtSecretKeyProvider keyProvider) {
        return NimbusJwtDecoder
                .withSecretKey(keyProvider.secretKey())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    /**
     * UserDetailsService로 사용자를 조회하고 PasswordEncoder로 비밀번호를 확인하는 인증 관리자를 구성합니다.
     */
    @Bean
    public AuthenticationManager authenticationManager(
            UserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder
    ) {
        DaoAuthenticationProvider authenticationProvider =
                new DaoAuthenticationProvider(userDetailsService);

        authenticationProvider.setPasswordEncoder(passwordEncoder);

        return new ProviderManager(authenticationProvider);
    }

    /** JWT의 role 클레임을 hasRole 규칙과 맞는 ROLE_ 권한으로 변환합니다. */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {

        JwtGrantedAuthoritiesConverter authoritiesConverter =
                new JwtGrantedAuthoritiesConverter();

        // JWT에서 role이라는 항목을 읽도록 설정
        authoritiesConverter.setAuthoritiesClaimName("role");

        // ADMIN을 ROLE_ADMIN으로 변환
        authoritiesConverter.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter =
                new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);

        return converter;
    }

    /**
     * 세션을 사용하지 않는 JWT 인증과 URL 권한 규칙, 공통 401·403 응답을 연결합니다.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            RestAuthenticationEntryPoint authenticationEntryPoint,
            RestAccessDeniedHandler accessDeniedHandler
    ) throws Exception {

        http
                // 토큰을 Authorization 헤더로 보내는 Stateless API이므로 서버 세션 기반 CSRF를 비활성화합니다.
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                )

                .authorizeHttpRequests(auth -> auth

                      // 토큰을 발급받기 전 필요한 회원가입·로그인은 인증 없이 허용합니다.
                      .requestMatchers(
                              "/api/users/signup",
                              "/api/users/login"
                      ).permitAll()

                      // 관리자 기능과 답변 등록은 ADMIN 권한을 가진 사용자만 허용합니다.
                      .requestMatchers("/api/admin/**").hasRole("ADMIN")
                      .requestMatchers(HttpMethod.POST, "/api/answers/**").hasRole("ADMIN")

                      // 위 규칙에 해당하지 않는 API는 유효한 JWT로 인증된 사용자만 허용합니다.
                      .anyRequest().authenticated()
              )

                // Authorization: Bearer 토큰을 Spring Security Resource Server가 검증하도록 연결합니다.
                .oauth2ResourceServer(oauth2 ->
                        oauth2
                                .authenticationEntryPoint(authenticationEntryPoint)
                                .accessDeniedHandler(accessDeniedHandler)
                                .jwt(jwt -> jwt.jwtAuthenticationConverter(
                                        jwtAuthenticationConverter
                                )
                                )
                );

        return http.build();
    }
}
