package com.inspirecamp7.techblog.global.exception;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.inspirecamp7.techblog.global.response.ApiResponse;
import com.inspirecamp7.techblog.global.security.exception.AuthErrorCode;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

	/**
	 * {@code @Valid} 검증에 실패하면 HTTP 400을 반환한다.
	 * 응답의 {@code data}에는 검증에 실패한 필드 이름과 필드별 오류 메시지 한 개씩을 담는다.
	 */
	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ApiResponse<Map<String, String>>> handleValidationException(
		MethodArgumentNotValidException ex
	) {
		Map<String, String> errors = new LinkedHashMap<>();
		for (FieldError error : ex.getFieldErrors()) {
			String message = Objects.requireNonNullElse(error.getDefaultMessage(), "입력값이 올바르지 않습니다.");
			// 빈 값에 형식이나 길이 오류도 발생하면 필수 입력 안내를 우선한다.
			if ("NotBlank".equals(error.getCode())) {
				errors.put(error.getField(), message);
			} else {
				errors.putIfAbsent(error.getField(), message);
			}
		}
		return ResponseEntity.badRequest().body(ApiResponse.failure(CommonErrorCode.INVALID_REQUEST, errors));
	}

	/**
	 * 요청 본문을 읽을 수 없거나 요청 파라미터를 지정된 타입으로 변환할 수 없을 때
	 * 필드별 오류 정보 없이 HTTP 400을 반환한다.
	 */
	@ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
	public ResponseEntity<ApiResponse<Void>> handleInvalidRequest() {
		return failure(CommonErrorCode.INVALID_REQUEST);
	}

	/**
	 * 이메일 중복 등 비즈니스 규칙 위반 시 예외에 담긴 도메인별 오류 코드와 메시지,
	 * HTTP 상태를 그대로 응답에 반영한다.
	 */
	@ExceptionHandler(BusinessException.class)
	public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException ex) {
		return failure(ex.getErrorCode());
	}

	/**
	 * 전용 처리기가 없는 예외를 처리한다. Spring MVC 예외는 해당 HTTP 상태를 유지하고,
	 * 예상하지 못한 예외는 상세 내용을 로그에만 남긴 뒤 HTTP 500을 반환한다.
	 *
	 * @throws Exception 인증·인가 예외는 Spring Security가 처리하도록 다시 던진다.
	 */
	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiResponse<Void>> handleException(Exception ex) throws Exception {
		// 메서드 보안에서 발생한 예외도 Spring Security의 401/403 처리기로 전달한다.
		if (ex instanceof AuthenticationException || ex instanceof AccessDeniedException) {
			throw ex;
		}
		if (ex instanceof ErrorResponse error) {
			return handleMvcError(error);
		}
		log.error("요청 처리 중 예기치 않은 오류가 발생했습니다.", ex);
		return failure(CommonErrorCode.INTERNAL_SERVER_ERROR);
	}

	/**
	 * Spring MVC의 HTTP 상태에 맞는 공통 오류 코드를 선택한다.
	 * 원래 상태와 응답 헤더를 유지해 HTTP 405의 {@code Allow} 같은 정보도 전달한다.
	 */
	private ResponseEntity<ApiResponse<Void>> handleMvcError(ErrorResponse error) {
		CommonErrorCode errorCode = switch (error.getStatusCode().value()) {
			case 404 -> CommonErrorCode.NOT_FOUND;
			case 405 -> CommonErrorCode.METHOD_NOT_ALLOWED;
			case 415 -> CommonErrorCode.UNSUPPORTED_MEDIA_TYPE;
			default -> error.getStatusCode().is4xxClientError()
				? CommonErrorCode.INVALID_REQUEST : CommonErrorCode.INTERNAL_SERVER_ERROR;
		};
		return new ResponseEntity<>(ApiResponse.failure(errorCode), error.getHeaders(), error.getStatusCode());
	}

	/**
	 * 오류 코드에 정의된 HTTP 상태와 메시지로 {@code data}가 {@code null}인 실패 응답을 만든다.
	 */
	private ResponseEntity<ApiResponse<Void>> failure(ErrorCode errorCode) {
		return ResponseEntity.status(errorCode.getStatus()).body(ApiResponse.failure(errorCode));
	}

	@ExceptionHandler(BadCredentialsException.class)
	public ResponseEntity<ApiResponse<Void>> handleBadCredentialsException() {
		return failure(AuthErrorCode.INVALID_CREDENTIALS);
	}
}
