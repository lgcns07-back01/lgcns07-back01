package com.inspirecamp7.techblog.domain.post.exception;

import org.springframework.http.HttpStatus;

import com.inspirecamp7.techblog.global.exception.ErrorCode;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PostErrorCode implements ErrorCode {
	NOT_AUTHOR(HttpStatus.FORBIDDEN, "POST_001", "본인이 작성한 게시글만 수정하거나 삭제할 수 있습니다."),
	NOT_FOUND(HttpStatus.NOT_FOUND, "POST_002", "게시글을 찾을 수 없습니다."),
	CATEGORY_NOT_FOUND(HttpStatus.NOT_FOUND, "POST_003", "카테고리를 찾을 수 없습니다."),
	VERSION_CONFLICT(HttpStatus.CONFLICT, "POST_004", "게시글이 변경되었습니다. 최신 내용을 확인해 주세요.");

	private final HttpStatus status;
	private final String code;
	private final String message;
}
