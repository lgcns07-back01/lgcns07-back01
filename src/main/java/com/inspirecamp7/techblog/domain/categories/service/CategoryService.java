package com.inspirecamp7.techblog.domain.categories.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inspirecamp7.techblog.domain.categories.dto.CategoryRequest;
import com.inspirecamp7.techblog.domain.categories.dto.CategoryResponse;
import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.exception.CategoryErrorCode;
import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.response.ApiResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryService {

	private final CategoryRepository categoryRepository;

	@PreAuthorize("hasRole('ADMIN')")
	@Transactional
	public CategoryResponse createCategory(@Valid CategoryRequest request) {
		isCategoryNameDuplicate(request.name());

		Category category = Category.builder()
			.name(request.name())
			.build();

		categoryRepository.save(category);

		return CategoryResponse.from(category);
	}

	public List<CategoryResponse> getCategories() {

		return categoryRepository.findAllByOrderByNameAsc()
			.stream()
			.map(CategoryResponse::from)
			.collect(Collectors.toList());
	}

	public CategoryResponse getCategory(Long categoryId) {
		return CategoryResponse.from(
			findCategory(categoryId)
		);
	}

	@Transactional
	@PreAuthorize("hasRole('ADMIN')")
	public void deleteCategory(Long categoryId) {
		Category category = findCategory(categoryId);
		categoryRepository.delete(category);
	}

	@Transactional
	@PreAuthorize("hasRole('ADMIN')")
	public CategoryResponse updateCategory(CategoryRequest request, Long categoryId) {
		return null;
	}

	// private void validateCategoryNotInUse(Long id) {
	// 	if (categoryRepository.existsPostByCategoryId(id)) {
	// 		throw new BusinessException(CategoryErrorCode.CATEGORY_IN_USE);
	// 	}
	// }
	private void isCategoryNameDuplicate(String name) {
		if (categoryRepository.existsByName(name)) {
			throw new BusinessException(CategoryErrorCode.CATEGORY_NAME_DUPLICATE);
		}
	}

	private Category findCategory(Long categoryId) {
		return categoryRepository.findById(categoryId)
			.orElseThrow(() ->
				new BusinessException(
					CategoryErrorCode.CATEGORY_NOT_FOUND
				)
			);
	}



}
