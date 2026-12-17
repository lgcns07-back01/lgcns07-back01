package com.inspirecamp7.techblog.domain.categories.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
	public ResponseEntity<ApiResponse<CategoryResponse>> createCategory(@Valid @RequestBody CategoryRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.of(categoryService.createCategory(request)));
	}

	@GetMapping
	public ApiResponse<List<CategoryResponse>> getCategories() {
		return ApiResponse.of(categoryService.getCategories());
	}

	@GetMapping("/{categoryId}")
	public ApiResponse<CategoryResponse> getCategory(@PathVariable Long categoryId) {
		return ApiResponse.of(categoryService.getCategory(categoryId));
	}

	@PutMapping("/{categoryId}")
	public ApiResponse<CategoryResponse> updateCategory(@PathVariable Long categoryId,
		@Valid @RequestBody CategoryRequest request) {
		return ApiResponse.of(categoryService.updateCategory(request, categoryId));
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
}
