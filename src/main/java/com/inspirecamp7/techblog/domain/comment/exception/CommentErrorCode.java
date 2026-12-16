package com.inspirecamp7.techblog.domain.comment.exception;

import com.inspirecamp7.techblog.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum CommentErrorCode implements ErrorCode {

    COMMENT_FORBIDDEN(HttpStatus.FORBIDDEN, "COMMENT_001", "본인이 작성한 댓글만 수정·삭제할 수 있습니다."),
    COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "COMMENT_002", "댓글을 찾을 수 없습니다.");

    private final HttpStatus status;
    private final String code;
    private final String message;
}
