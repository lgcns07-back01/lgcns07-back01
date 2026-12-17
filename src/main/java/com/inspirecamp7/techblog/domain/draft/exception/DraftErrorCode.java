package com.inspirecamp7.techblog.domain.draft.exception;

import org.springframework.http.HttpStatus;

import com.inspirecamp7.techblog.global.exception.ErrorCode;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum DraftErrorCode implements ErrorCode {

	DRAFT_NOT_FOUND(HttpStatus.NOT_FOUND, "DRAFT_001", "존재하지 않는 글입니다."),
	DRAFT_VERSION_CONFLICT(HttpStatus.CONFLICT, "DRAFT_002", "글의 버전이 일치하지 않습니다."),
	DRAFT_ORIGINAL_POST_CHANGED(HttpStatus.CONFLICT, "DRAFT_003", "원본 글이 변경되었습니다."),
	DRAFT_ORIGINAL_POST_DELETED(HttpStatus.CONFLICT, "DRAFT_004", "원본 글이 삭제되었습니다."),
	DRAFT_INVALID_ORIGINAL_POST(HttpStatus.NOT_FOUND, "DRAFT_005", "원본 글이 유효하지 않습니다."),
	DRAFT_PUBLISH_INVALID(HttpStatus.BAD_REQUEST, "DRAFT_006", "글을 발행할 수 없습니다."),
	DRAFT_EDIT_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "DRAFT_007", "원본 글의 수정 시각을 확인할 수 없어 수정안을 저장할 수 없습니다.");

	private final HttpStatus status;
	private final String code;
	private final String message;
}
