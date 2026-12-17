package com.inspirecamp7.techblog.domain.post.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CommentCreateRequest(
	@NotBlank(message = "댓글을 입력해 주세요.")
	@Size(max = 10000, message = "댓글은 {max}자 이하여야 합니다.")
	String content
) {
}
