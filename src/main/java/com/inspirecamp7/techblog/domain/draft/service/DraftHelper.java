package com.inspirecamp7.techblog.domain.draft.service;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.PostCategoryRepository;
import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.draft.repository.DraftRepository;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.exception.CommonErrorCode;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class DraftHelper {

	private final PostCategoryRepository categories;
	private final DraftRepository drafts;
	private final PostRepository posts;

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

	Draft findForChange(Long draftId, Long userId, Long version) {
		Draft draft = findOwnedDraft(draftId, userId);
		validateVersion(draft.getVersion(), version);
		return draft;
	}

	DraftRepository.PublishTarget findPublishTarget(Long draftId, Long userId, Long version) {
		var target = drafts.findPublishTarget(draftId, userId)
			.orElseThrow(() -> new BusinessException(DraftErrorCode.DRAFT_NOT_FOUND));
		validateVersion(target.getVersion(), version);
		return target;
	}

	Draft lockForPublish(Long draftId, Long userId, Long version) {
		// 부모 삭제의 ON DELETE SET NULL과 같은 순서로 카테고리, 원문, 초안을 잠근다.
		var target = findPublishTarget(draftId, userId, version);
		findOptionalCategory(target.getCategoryId());
		if (target.getOriginalPostId() != null) {
			posts.findForUpdateById(target.getOriginalPostId())
				.orElseThrow(() -> new BusinessException(DraftErrorCode.DRAFT_ORIGINAL_POST_DELETED));
		}

		// 부모 잠금을 기다리는 동안 다른 탭에서 초안을 재저장했을 수 있다.
		Draft draft = drafts.findForUpdateByIdAndUserId(draftId, userId)
			.orElseThrow(() -> new BusinessException(DraftErrorCode.DRAFT_NOT_FOUND));
		validateVersion(draft.getVersion(), version);
		return draft;
	}

	static void validateVersion(Long current, Long version) {
		if (!current.equals(version)) {
			throw new BusinessException(DraftErrorCode.DRAFT_VERSION_CONFLICT);
		}
	}

	void flushChanges() {
		try {
			// 커밋 전에 @Version 충돌을 변환하고 감사 필드와 버전을 응답에 반영한다.
			drafts.flush();
		} catch (OptimisticLockingFailureException ex) {
			throw new BusinessException(DraftErrorCode.DRAFT_VERSION_CONFLICT);
		}
	}

	Category findOptionalCategory(Long categoryId) {
		if (categoryId == null) {
			return null;
		}
		return categories.findById(categoryId)
			.orElseThrow(() -> new BusinessException(PostErrorCode.CATEGORY_NOT_FOUND));
	}
}
