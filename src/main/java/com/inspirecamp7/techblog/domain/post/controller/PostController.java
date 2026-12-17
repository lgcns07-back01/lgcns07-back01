package com.inspirecamp7.techblog.domain.post.controller;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import com.inspirecamp7.techblog.domain.post.dto.PostRequest;
import com.inspirecamp7.techblog.domain.post.dto.PostResponse.*;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.service.PostService;
import com.inspirecamp7.techblog.global.response.ApiErrorResponse;
import com.inspirecamp7.techblog.global.response.ApiResponse;
import com.inspirecamp7.techblog.global.security.details.CustomUserDetails;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostController {

	private final PostService postService;

	// 조회 시점의 버전 검사를 통과한 뒤 커밋 중에 발생한 충돌도 같은 응답으로 처리한다.
	@ExceptionHandler(OptimisticLockingFailureException.class)
	public ResponseEntity<ApiErrorResponse> handleVersionConflict() {
		var code = PostErrorCode.VERSION_CONFLICT;
		return ResponseEntity.status(code.getStatus()).body(ApiErrorResponse.of(code));
	}

	@PostMapping
	public ResponseEntity<ApiResponse<Id>> create(@AuthenticationPrincipal CustomUserDetails user,
		@Valid @RequestBody PostRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.of(postService.create(user.getId(), request)));
	}

	@GetMapping
	public ApiResponse<PageData> getPosts(@RequestParam(defaultValue = "0") int page,
		@RequestParam(defaultValue = "10") int size,
		@RequestParam(defaultValue = "createdAt,desc") String sort,
		@RequestParam(required = false) String keyword,
		@RequestParam(required = false) Long categoryId,
		@RequestParam(required = false) Long userId) {
		return ApiResponse.of(postService.getPosts(page, size, sort, keyword, categoryId, userId));
	}

	@GetMapping("/{postId}")
	public ApiResponse<Detail> getPost(@PathVariable Long postId) {
		return ApiResponse.of(postService.getPost(postId));
	}

	@PutMapping("/{postId}")
	public ApiResponse<Id> update(@PathVariable Long postId, @AuthenticationPrincipal CustomUserDetails user,
		@Valid @RequestBody PostRequest request) {
		return ApiResponse.of(postService.update(postId, user.getId(), request));
	}

	@DeleteMapping("/{postId}")
	public ResponseEntity<Void> delete(@PathVariable Long postId, @AuthenticationPrincipal CustomUserDetails user) {
		postService.delete(postId, user.getId());
		return ResponseEntity.noContent().build();
	}

}
