package com.inspirecamp7.techblog.domain.user.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.inspirecamp7.techblog.domain.user.dto.UserCreateRequest;
import com.inspirecamp7.techblog.domain.user.dto.UserCreateResponse;
import com.inspirecamp7.techblog.domain.user.service.UserService;
import com.inspirecamp7.techblog.global.response.ApiResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

	private final UserService userService;

	@PostMapping
	public ResponseEntity<ApiResponse<UserCreateResponse>> addUser(@Valid @RequestBody UserCreateRequest request) {
		UserCreateResponse response = userService.register(request);
		return ResponseEntity.ok(ApiResponse.success(response));
	}
}
