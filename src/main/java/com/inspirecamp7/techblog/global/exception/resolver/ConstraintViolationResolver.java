package com.inspirecamp7.techblog.global.exception.resolver;

import java.util.Optional;

import com.inspirecamp7.techblog.global.exception.ErrorCode;

/**
 * 제약조건 위반 해결기
 */
public interface ConstraintViolationResolver {

	Optional<ErrorCode> resolve(String constraintName);
}
