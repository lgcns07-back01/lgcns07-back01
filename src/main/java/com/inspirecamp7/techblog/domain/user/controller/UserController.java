package com.inspirecamp7.techblog.domain.user.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.inspirecamp7.techblog.domain.user.dto.UserMeResponse;
import com.inspirecamp7.techblog.domain.user.service.UserService;
import com.inspirecamp7.techblog.global.response.ApiResponse;
import com.inspirecamp7.techblog.global.security.details.CustomUserDetails;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

	private final UserService userService;

	@GetMapping("/me")
	public ResponseEntity<ApiResponse<UserMeResponse>> getMe(
		@AuthenticationPrincipal CustomUserDetails userDetails) {

		UserMeResponse response = userService.getMe(userDetails.getId());
		return ResponseEntity.ok(ApiResponse.success(response));
	}

}
