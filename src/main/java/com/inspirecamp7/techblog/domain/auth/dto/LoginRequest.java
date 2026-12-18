package com.inspirecamp7.techblog.domain.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LoginRequest(
	@NotBlank(message = "이메일을 입력해 주세요.")
	@Email(message = "올바른 이메일 형식이 아닙니다.")
	@Size(max = 255, message = "이메일은 {max}자 이하여야 합니다.")
	String email,

	@NotBlank(message = "비밀번호를 입력해 주세요.")
	@Pattern(
		regexp = "^[a-zA-Z0-9!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>\\/?~]+$",
		message = "비밀번호는 영문, 숫자, 특수문자만 사용할 수 있습니다."
	)
	@Size(min = 8, max = 72, message = "비밀번호는 {min}자 이상 {max}자 이하여야 합니다.")
	String password
) {
}
