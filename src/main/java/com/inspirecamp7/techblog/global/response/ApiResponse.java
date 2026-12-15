package com.inspirecamp7.techblog.global.response;

import com.inspirecamp7.techblog.global.exception.ErrorCode;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ApiResponse<T> {

	private final boolean success;
	private final String code;
	private final String message;
	private final T data;

	public static <T> ApiResponse<T> success(T data) {
		return new ApiResponse<>(true, "SUCCESS", "요청 성공", data);
	}

	public static <T> ApiResponse<T> success(String message, T data) {
		return new ApiResponse<>(true, "SUCCESS", message, data);
	}

	public static ApiResponse<Void> success() {
		return new ApiResponse<>(true, "SUCCESS", "요청 성공", null);
	}

	public static ApiResponse<Void> failure(String code, String message) {
		return new ApiResponse<>(false, code, message, null);
	}

	public static ApiResponse<Void> failure(ErrorCode errorCode) {
		return failure(errorCode, null);
	}

	public static <T> ApiResponse<T> failure(ErrorCode errorCode, T data) {
		return new ApiResponse<>(false, errorCode.getCode(), errorCode.getMessage(), data);
	}
}
