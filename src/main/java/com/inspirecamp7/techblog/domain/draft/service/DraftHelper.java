package com.inspirecamp7.techblog.domain.draft.service;

import org.springframework.stereotype.Component;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class DraftHelper {

	private final CategoryRepository categories;

	Category findOptionalCategory(Long categoryId) {
		if (categoryId == null) {
			return null;
		}
		return categories.findForPostById(categoryId)
			.orElseThrow(() -> new BusinessException(PostErrorCode.CATEGORY_NOT_FOUND));
	}
}
