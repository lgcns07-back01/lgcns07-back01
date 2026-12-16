package com.inspirecamp7.techblog.domain.auth.dto;

import com.inspirecamp7.techblog.domain.user.entitiy.User;

public record UserCreateResponse(Long id, String email, String nickname) {

	public static UserCreateResponse from(User user) {
		return new UserCreateResponse(user.getId(), user.getEmail(), user.getNickname());
	}
}
