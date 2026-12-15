package com.inspirecamp7.techblog.domain.auth.service;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inspirecamp7.techblog.domain.auth.dto.LoginRequest;
import com.inspirecamp7.techblog.domain.auth.dto.LoginResponse;
import com.inspirecamp7.techblog.domain.auth.dto.UserCreateRequest;
import com.inspirecamp7.techblog.domain.auth.dto.UserCreateResponse;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.exception.UserErrorCode;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.security.exception.AuthErrorCode;
import com.inspirecamp7.techblog.global.security.jwt.JwtTokenProvider;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {

	private final AuthenticationManager authenticationManager;
	private final JwtTokenProvider jwtTokenProvider;
	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;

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

	@Transactional
	public UserCreateResponse signup(UserCreateRequest request) {
		validateDuplicateEmail(request.email());
		validateDuplicateNickname(request.nickname());

		User user = User.builder()
			.email(request.email())
			.nickname(request.nickname())
			.password(passwordEncoder.encode(request.password()))
			.build();

		return UserCreateResponse.from(
			userRepository.save(user)
		);
	}

	private void validateDuplicateEmail(String email) {
		if (userRepository.existsByEmail(email)) {
			throw new BusinessException(UserErrorCode.DUPLICATE_EMAIL);
		}
	}

	private void validateDuplicateNickname(String nickname) {
		if (userRepository.existsByNickname(nickname)) {
			throw new BusinessException(UserErrorCode.DUPLICATE_NICKNAME);
		}
	}
}
