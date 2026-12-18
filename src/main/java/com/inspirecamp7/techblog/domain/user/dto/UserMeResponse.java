package com.inspirecamp7.techblog.domain.user.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.entitiy.UserRole;

public record UserMeResponse(
	Long id,
	String email,
	String nickname,
	@JsonProperty("isAdmin") boolean isAdmin
) {
	public static UserMeResponse from(User user) {
		return new UserMeResponse(
			user.getId(),
			user.getEmail(),
			user.getNickname(),
			user.getRole() == UserRole.ADMIN
		);
	}
}
