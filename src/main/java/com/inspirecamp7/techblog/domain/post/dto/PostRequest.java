package com.inspirecamp7.techblog.domain.post.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record PostRequest(
	@NotNull(message = "카테고리를 선택해 주세요.")
	@Positive(message = "카테고리 번호를 확인해 주세요.")
	Long categoryId,

	@NotBlank(message = "제목을 입력해 주세요.")
	@Size(max = 255, message = "제목은 {max}자 이하여야 합니다.")
	String title,

	@NotBlank(message = "본문을 입력해 주세요.")
	String content,

	@PositiveOrZero
	Long version
) {
	public PostRequest(Long categoryId, String title, String content) {
		this(categoryId, title, content, null);
	}
}
