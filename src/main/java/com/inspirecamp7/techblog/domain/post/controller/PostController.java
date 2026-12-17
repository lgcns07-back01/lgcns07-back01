package com.inspirecamp7.techblog.domain.post.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import com.inspirecamp7.techblog.domain.post.dto.CommentCreateRequest;
import com.inspirecamp7.techblog.domain.post.dto.PostRequest;
import com.inspirecamp7.techblog.domain.post.dto.PostResponse.*;
import com.inspirecamp7.techblog.domain.post.service.PostService;
import com.inspirecamp7.techblog.global.response.ApiResponse;
import com.inspirecamp7.techblog.global.security.details.CustomUserDetails;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostController {

	private final PostService postService;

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

	@PostMapping("/{postId}/comments")
	public ApiResponse<CommentInfo> addComment(@PathVariable Long postId, @AuthenticationPrincipal CustomUserDetails user,
		@Valid @RequestBody CommentCreateRequest request) {
		return ApiResponse.of(postService.addComment(postId, user.getId(), request.content()));
	}
}
