package com.inspirecamp7.techblog.domain.categories.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(

	@NotBlank(message = "카테고리 이름은 필수 입력 항목입니다.")
	@Size(max = 30, message = "카테고리 이름은 {max}자 이하여야 합니다.")
	String name
) {
	public CategoryRequest {
		if (name != null) {
			name = name.strip();
		}
	}
}
