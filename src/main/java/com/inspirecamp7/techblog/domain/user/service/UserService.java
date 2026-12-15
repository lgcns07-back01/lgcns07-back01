package com.inspirecamp7.techblog.domain.user.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inspirecamp7.techblog.domain.user.dto.UserCreateRequest;
import com.inspirecamp7.techblog.domain.user.dto.UserCreateResponse;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.exception.UserErrorCode;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;

	@Transactional
	public UserCreateResponse register(UserCreateRequest request) {
		validateDuplicateEmail(request.email());
		validateDuplicateNickname(request.nickname());

		User user = User.builder()
			.email(request.email())
			.nickname(request.nickname())
			.password(passwordEncoder.encode(request.password()))
			.build();

		return UserCreateResponse.from(userRepository.save(user));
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
