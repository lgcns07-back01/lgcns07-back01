package com.inspirecamp7.techblog.domain.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record LoginResponse(

	String accessToken,

	String accessTokenType,

	Long accessTokenExpirationTime,

	String email,

    @JsonProperty("isAdmin") boolean isAdmin

) {
	public static LoginResponse of(
		String accessToken,
		Long accessTokenExpirationTime,
		String email, boolean isAdmin) {

		return new LoginResponse(
			accessToken,
			"Bearer",
			accessTokenExpirationTime,
			email,
            isAdmin);
	}
}
