package com.inspirecamp7.techblog.domain.user.dto;

import org.aspectj.weaver.ast.Not;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;


public record UserCreateRequest(

	@NotBlank
	@Email
	@Size(max=255)
	String email,

	@NotBlank
	@Size(min=8)
	String password
	,
	@NotBlank
	@Size(max=32)
	String nickname


) {
}
