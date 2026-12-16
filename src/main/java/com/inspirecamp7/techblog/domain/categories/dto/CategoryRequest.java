package com.inspirecamp7.techblog.domain.categories.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(

	@NotBlank(message = "카테고리 이름은 필수 입력 항목입니다.")
	@Size(min = 1, max = 30, message = "카테고리 이름은 1~30자 이내로 입력해주세요.")
	String name
) {
}
