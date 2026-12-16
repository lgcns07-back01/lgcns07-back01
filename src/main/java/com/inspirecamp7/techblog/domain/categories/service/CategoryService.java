package com.inspirecamp7.techblog.domain.categories.service;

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


	private void isCategoryNameDuplicate(String name) {
		if (categoryRepository.existsByName(name)) {
			throw new BusinessException(CategoryErrorCode.CATEGORY_NAME_DUPLICATE);
		}
	}

	// private void validateCategoryNotInUse(Long id) {
	// 	if (categoryRepository.existsPostByCategoryId(id)) {
	// 		throw new BusinessException(CategoryErrorCode.CATEGORY_IN_USE);
	// 	}
	// }


}
