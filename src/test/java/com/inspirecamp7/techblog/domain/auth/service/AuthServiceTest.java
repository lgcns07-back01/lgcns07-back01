package com.inspirecamp7.techblog.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.inspirecamp7.techblog.domain.auth.dto.UserCreateRequest;
import com.inspirecamp7.techblog.domain.user.exception.UserErrorCode;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.security.jwt.JwtTokenProvider;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

	private final UserCreateRequest request = new UserCreateRequest("user@example.org", "test-password", "tester");

	@Mock
	private AuthenticationManager authenticationManager;

	@Mock
	private JwtTokenProvider jwtTokenProvider;

	@Mock
	private UserRepository userRepository;

	@Mock
	private PasswordEncoder passwordEncoder;

	@InjectMocks
	private AuthService authService;

	@Test
	void rejectsDuplicateEmailBeforeSaving() {
		when(userRepository.existsByEmail(request.email())).thenReturn(true);

		assertDuplicate(UserErrorCode.DUPLICATE_EMAIL);
	}

	@Test
	void rejectsDuplicateNicknameBeforeSaving() {
		when(userRepository.existsByNickname(request.nickname())).thenReturn(true);

		assertDuplicate(UserErrorCode.DUPLICATE_NICKNAME);
	}

	private void assertDuplicate(UserErrorCode expected) {
		assertThatThrownBy(() -> authService.signup(request))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(expected);
		verifyNoInteractions(passwordEncoder);
		verify(userRepository, never()).save(any());
	}
}
