package com.inspirecamp7.techblog.domain.categories.exception.resolver;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.inspirecamp7.techblog.domain.categories.exception.CategoryErrorCode;
import com.inspirecamp7.techblog.global.exception.ErrorCode;
import com.inspirecamp7.techblog.global.exception.resolver.ConstraintViolationResolver;

@Component
public class CategoryConstraintResolver implements ConstraintViolationResolver {

	private static final String UNIQUE_CATEGORY_NAME = "unique_category_name";

	@Override
	public Optional<ErrorCode> resolve(String constraintName) {
		if (UNIQUE_CATEGORY_NAME.equalsIgnoreCase(constraintName)) {
			return Optional.of(CategoryErrorCode.CATEGORY_NAME_DUPLICATE);
		}
		return Optional.empty();
	}
}
