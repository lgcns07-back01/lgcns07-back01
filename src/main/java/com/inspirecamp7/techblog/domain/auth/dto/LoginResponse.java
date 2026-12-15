package com.inspirecamp7.techblog.domain.auth.dto;

public record LoginResponse(

	String accessToken,

	String accessTokenType,

	Long accessTokenExpirationTime,

	String email
) {
	public static LoginResponse of(
		String accessToken,
		Long accessTokenExpirationTime,
		String email) {

		return new LoginResponse(
			accessToken,
			"Bearer",
			accessTokenExpirationTime,
			email);
	}
}
