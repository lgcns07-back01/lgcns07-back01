package com.inspirecamp7.techblog.domain.user.dto;

import com.inspirecamp7.techblog.domain.user.entitiy.User;

public record UserMeResponse(
	Long id,
	String email,
	String nickname
) {
	public static UserMeResponse from(User user) {
		return new UserMeResponse(user.getId(), user.getEmail(), user.getNickname());
	}
}
