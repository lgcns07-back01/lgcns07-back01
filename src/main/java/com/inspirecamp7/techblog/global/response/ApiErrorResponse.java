package com.inspirecamp7.techblog.global.response;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.inspirecamp7.techblog.global.exception.ErrorCode;

public record ApiErrorResponse(
	String code,
	String message,
	@JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, String> errors
) {

	public static ApiErrorResponse of(ErrorCode errorCode) {
		return of(errorCode, Map.of());
	}

	public static ApiErrorResponse of(ErrorCode errorCode, Map<String, String> errors) {
		return new ApiErrorResponse(errorCode.getCode(), errorCode.getMessage(), errors);
	}
}
