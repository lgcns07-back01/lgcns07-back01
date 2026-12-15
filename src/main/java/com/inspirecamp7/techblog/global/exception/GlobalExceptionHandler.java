package com.inspirecamp7.techblog.global.exception;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.inspirecamp7.techblog.global.response.ApiResponse;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	@ExceptionHandler(BusinessException.class)
	public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException ex) {
		return failure(ex.getErrorCode());
	}

	@Override
	protected ResponseEntity<Object> createResponseEntity(
		@Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request
	) {
		CommonErrorCode errorCode = switch (statusCode.value()) {
			case 404 -> CommonErrorCode.NOT_FOUND;
			case 405 -> CommonErrorCode.METHOD_NOT_ALLOWED;
			case 415 -> CommonErrorCode.UNSUPPORTED_MEDIA_TYPE;
			default -> statusCode.is4xxClientError()
				? CommonErrorCode.INVALID_REQUEST : CommonErrorCode.INTERNAL_SERVER_ERROR;
		};
		return new ResponseEntity<>(ApiResponse.failure(errorCode), headers, statusCode);
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiResponse<Void>> handleUnexpectedException(Exception ex) throws Exception {
		// 메서드 보안에서 발생한 예외도 Spring Security의 401/403 처리기로 전달한다.
		if (ex instanceof AuthenticationException || ex instanceof AccessDeniedException) {
			throw ex;
		}
		log.error("요청 처리 중 예기치 않은 오류가 발생했습니다.", ex);
		return failure(CommonErrorCode.INTERNAL_SERVER_ERROR);
	}

	private ResponseEntity<ApiResponse<Void>> failure(ErrorCode errorCode) {
		return ResponseEntity.status(errorCode.getStatus()).body(ApiResponse.failure(errorCode));
	}
}
