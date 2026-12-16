package com.inspirecamp7.techblog.domain.categories.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.inspirecamp7.techblog.domain.categories.dto.CategoryRequest;
import com.inspirecamp7.techblog.domain.categories.dto.CategoryResponse;
import com.inspirecamp7.techblog.domain.categories.service.CategoryService;
import com.inspirecamp7.techblog.global.response.ApiResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

	private final CategoryService categoryService;

	@PostMapping
	public ResponseEntity<ApiResponse<CategoryResponse>> createCategory(
		@RequestBody
		@Valid
		CategoryRequest request) {

		CategoryResponse response = categoryService.createCategory(request);

		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.of(response));
	}

}
