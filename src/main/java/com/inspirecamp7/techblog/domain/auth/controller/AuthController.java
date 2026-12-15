package com.inspirecamp7.techblog.domain.auth.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.inspirecamp7.techblog.domain.auth.dto.LoginRequest;
import com.inspirecamp7.techblog.domain.auth.dto.LoginResponse;
import com.inspirecamp7.techblog.domain.auth.dto.UserCreateRequest;
import com.inspirecamp7.techblog.domain.auth.dto.UserCreateResponse;
import com.inspirecamp7.techblog.domain.auth.service.AuthService;
import com.inspirecamp7.techblog.global.response.ApiResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

	private final AuthService authService;

	@PostMapping("/login")
	public ResponseEntity<ApiResponse<LoginResponse>> login(
		@RequestBody
		@Valid
		LoginRequest request) {

		LoginResponse response = authService.login(request);
		return ResponseEntity.ok(
			ApiResponse.success(response));
	}

	@PostMapping("/signup")
	public ResponseEntity<ApiResponse<UserCreateResponse>> signup(
		@RequestBody
		@Valid
		UserCreateRequest request) {
		UserCreateResponse response = authService.signup(request);
		return ResponseEntity.status(
				HttpStatus.CREATED).
			body(ApiResponse.success(response));
	}
}
