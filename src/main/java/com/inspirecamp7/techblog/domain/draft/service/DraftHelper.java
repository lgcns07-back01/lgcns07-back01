package com.inspirecamp7.techblog.domain.draft.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;
import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.draft.repository.DraftRepository;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.exception.CommonErrorCode;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class DraftHelper {

	private final CategoryRepository categories;
	private final DraftRepository drafts;

	PageRequest pageRequest(int page, int size) {
		if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
			throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
		}
		return PageRequest.of(page, size);
	}

	Draft findOwnedDraft(Long draftId, Long userId) {
		return drafts.findByIdAndUserId(draftId, userId)
			.orElseThrow(() -> new BusinessException(DraftErrorCode.DRAFT_NOT_FOUND));
	}

	Category findOptionalCategory(Long categoryId) {
		if (categoryId == null) {
			return null;
		}
		return categories.findForPostById(categoryId)
			.orElseThrow(() -> new BusinessException(PostErrorCode.CATEGORY_NOT_FOUND));
	}
}
