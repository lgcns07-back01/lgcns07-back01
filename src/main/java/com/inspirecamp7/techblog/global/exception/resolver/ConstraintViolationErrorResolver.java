package com.inspirecamp7.techblog.global.exception.resolver;

import java.util.List;
import java.util.Optional;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.stereotype.Component;

import com.inspirecamp7.techblog.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class ConstraintViolationErrorResolver {

	private final List<ConstraintViolationResolver> constraintResolvers;

	public Optional<ErrorCode> resolve(Throwable ex) {
		return findConstraintName(ex)
			.flatMap(this::findErrorCode);
	}

	private Optional<String> findConstraintName(Throwable ex) {
		Throwable cause = ex;

		while (cause != null) {
			if (cause instanceof ConstraintViolationException violation) {
				return Optional.ofNullable(violation.getConstraintName());
			}

			cause = cause.getCause();
		}

		return Optional.empty();
	}

	private Optional<ErrorCode> findErrorCode(String constraintName) {
		for (ConstraintViolationResolver resolver : constraintResolvers) {
			Optional<ErrorCode> errorCode = resolver.resolve(constraintName);

			if (errorCode.isPresent()) {
				return errorCode;
			}
		}

		return Optional.empty();
	}
}
