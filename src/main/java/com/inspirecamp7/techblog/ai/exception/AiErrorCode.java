package com.inspirecamp7.techblog.ai.exception;

import org.springframework.http.HttpStatus;

import com.inspirecamp7.techblog.global.exception.ErrorCode;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AiErrorCode implements ErrorCode {
	AI_RESPONSE_FAILED(HttpStatus.BAD_GATEWAY, "AI_001", "AI가 답을 만들지 못했습니다. 잠시 후 다시 시도해 주세요.");

	private final HttpStatus status;
	private final String code;
	private final String message;
}
