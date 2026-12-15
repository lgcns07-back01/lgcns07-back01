package com.inspirecamp7.techblog.domain.user.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inspirecamp7.techblog.domain.user.dto.UserCreateRequest;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	@Transactional
	public Long register(UserCreateRequest request) {
		validateDuplicateEmail(request.email());
		validateDuplicateNickname(request.nickname());

		User user= User.builder()
			.email(request.email())
			.nickname(request.nickname())
			.password(passwordEncoder.encode(request.password()))
			.build();

		userRepository.save(user);

		return user.getId();
	}


	private void validateDuplicateEmail(String email) {
		if (userRepository.existsByEmail(email)) {
			throw new IllegalArgumentException("중복된 이메일");   // 공통에러 로 수정해야한다
		}
	}

	private void validateDuplicateNickname(String nickname) {
		if (userRepository.existsByNickname(nickname)) {
			throw new IllegalArgumentException("중복된 닉네임"); // 공통에러 로 수정해야한다
		}
	}


}
