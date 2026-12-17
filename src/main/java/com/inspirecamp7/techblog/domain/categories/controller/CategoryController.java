package com.inspirecamp7.techblog.domain.categories.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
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

	@GetMapping
	public ResponseEntity<ApiResponse<List<CategoryResponse>>> getCategories()
	{
		List<CategoryResponse> response = categoryService.getCategories();

		return ResponseEntity.ok()
			.body(ApiResponse.of(response));
	}

	@GetMapping("/{categoryId}")
	public ResponseEntity<ApiResponse<CategoryResponse>> getCategory(
		@PathVariable Long categoryId
		)
	{
		CategoryResponse response = categoryService.getCategory(categoryId);

		return ResponseEntity.ok()
			.body(ApiResponse.of(response));
	}

	@DeleteMapping("/{categoryId}")
	public ResponseEntity<ApiResponse<Void>> deleteCategory(
		@PathVariable Long categoryId
		)
	{
		categoryService.deleteCategory(categoryId);

		return ResponseEntity.noContent()
			.build();
	}


	@PutMapping("/{categoryId}")
	public ResponseEntity<ApiResponse<CategoryResponse>> updateCategory(
		@RequestBody @Valid
		CategoryRequest request,

		@PathVariable Long categoryId){

		CategoryResponse response = categoryService.updateCategory(request, categoryId);

		return ResponseEntity.ok()
			.body(ApiResponse.of(response));
	}

}
