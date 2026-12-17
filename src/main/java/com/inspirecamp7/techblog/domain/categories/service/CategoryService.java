package com.inspirecamp7.techblog.domain.categories.service;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inspirecamp7.techblog.domain.categories.dto.CategoryRequest;
import com.inspirecamp7.techblog.domain.categories.dto.CategoryResponse;
import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.exception.CategoryErrorCode;
import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.exception.CommonErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryService {

	private final CategoryRepository categoryRepository;
	private final PostRepository postRepository;

	@PreAuthorize("hasRole('ADMIN')")
	@Transactional
	public CategoryResponse createCategory(CategoryRequest request) {
		if (categoryRepository.existsByName(request.name())) {
			throw new BusinessException(CategoryErrorCode.CATEGORY_NAME_DUPLICATE);
		}
		return CategoryResponse.from(categoryRepository.save(new Category(request.name())));
	}

	public List<CategoryResponse> getCategories() {
		return categoryRepository.findAllByOrderByNameAsc().stream()
			.map(CategoryResponse::from)
			.toList();
	}

	public CategoryResponse getCategory(Long categoryId) {
		validateCategoryId(categoryId);
		return categoryRepository.findById(categoryId)
			.map(CategoryResponse::from)
			.orElseThrow(() -> new BusinessException(CategoryErrorCode.CATEGORY_NOT_FOUND));
	}

	@PreAuthorize("hasRole('ADMIN')")
	@Transactional
	public CategoryResponse updateCategory(CategoryRequest request, Long categoryId) {
		Category category = findCategoryForUpdate(categoryId);
		if (categoryRepository.existsByNameAndIdNot(request.name(), categoryId)) {
			throw new BusinessException(CategoryErrorCode.CATEGORY_NAME_DUPLICATE);
		}

		category.update(request.name());
		// JPA Auditing이 수정 시간을 갱신한 뒤 응답을 만든다.
		categoryRepository.flush();
		return CategoryResponse.from(category);
	}

	@PreAuthorize("hasRole('ADMIN')")
	@Transactional
	public void deleteCategory(Long categoryId) {
		Category category = findCategoryForUpdate(categoryId);
		if (postRepository.existsByCategoryId(categoryId)) {
			throw new BusinessException(CategoryErrorCode.CATEGORY_IN_USE);
		}
		categoryRepository.delete(category);
	}

	private Category findCategoryForUpdate(Long categoryId) {
		validateCategoryId(categoryId);
		return categoryRepository.findForUpdateById(categoryId)
			.orElseThrow(() -> new BusinessException(CategoryErrorCode.CATEGORY_NOT_FOUND));
	}

	private void validateCategoryId(Long categoryId) {
		if (categoryId < 1) {
			throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
		}
	}
}
