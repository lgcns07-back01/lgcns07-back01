package com.inspirecamp7.techblog.domain.categories.exception;

import org.springframework.http.HttpStatus;

import com.inspirecamp7.techblog.global.exception.ErrorCode;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CategoryErrorCode implements ErrorCode {

	CATEGORY_NAME_DUPLICATE(
		HttpStatus.CONFLICT,
		"CATEGORY_001",
		"카테고리 이름이 중복되었습니다."
	),
	CATEGORY_NOT_FOUND(
		HttpStatus.NOT_FOUND,
		"CATEGORY_002",
		"존재하지 않는 카테고리입니다."
	),

	CATEGORY_IN_USE(
		HttpStatus.CONFLICT,
		"CATEGORY_003",
		"게시글이 존재하는 카테고리는 삭제할 수 없습니다."
	);

	private final HttpStatus status;
	private final String code;
	private final String message;

}
