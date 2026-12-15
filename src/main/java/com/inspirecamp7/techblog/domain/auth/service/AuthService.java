package com.inspirecamp7.techblog.domain.auth.service;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import com.inspirecamp7.techblog.domain.auth.dto.LoginRequest;
import com.inspirecamp7.techblog.domain.auth.dto.LoginResponse;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.security.exception.AuthErrorCode;
import com.inspirecamp7.techblog.global.security.jwt.JwtTokenProvider;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {

	private final AuthenticationManager authenticationManager;
	private final JwtTokenProvider jwtTokenProvider;

	public LoginResponse login(LoginRequest request) {
		try {
			Authentication authentication = authenticationManager.authenticate(
				UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password())
			);
			String accessToken = jwtTokenProvider.createAccessToken(authentication.getName());
			return new LoginResponse(accessToken);
		} catch (BadCredentialsException ex) {
			throw new BusinessException(AuthErrorCode.INVALID_CREDENTIALS);
		}
	}
}
