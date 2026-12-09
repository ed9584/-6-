package com.example.school_complaint_backend.security;

/** 인증·인가 오류 응답에 공통으로 사용하는 JSON 데이터 구조입니다. */
public record SecurityErrorResponse(String code, String message) {
}
