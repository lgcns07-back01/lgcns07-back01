package com.inspirecamp7.techblog.domain.draft.service;

import org.springframework.stereotype.Component;

import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.post.dto.PostRequest;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.domain.post.service.PostService;
import com.inspirecamp7.techblog.global.exception.BusinessException;

import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class DraftPublishHelper {

	private final PostRepository posts;
	private final PostService postService;
	private final Validator validator;

	Long publish(Draft draft, Long userId) {
		if (draft.isOriginalPostDeleted()) {
			throw new BusinessException(DraftErrorCode.DRAFT_ORIGINAL_POST_DELETED);
		}
		PostRequest request = validatedRequest(draft);
		if (draft.isNew()) {
			return postService.create(userId, request).id();
		}

		Long postId = draft.getOriginalPost().getId();
		validateLockedOriginal(postId, draft, userId);
		return postService.update(postId, userId, request).id();
	}

	private PostRequest validatedRequest(Draft draft) {
		Long categoryId = draft.getCategory() == null ? null : draft.getCategory().getId();
		var request = new PostRequest(categoryId, draft.getTitle(), draft.getContent());
		if (!validator.validate(request).isEmpty()) {
			throw new BusinessException(DraftErrorCode.DRAFT_PUBLISH_INVALID);
		}
		return request;
	}

	private void validateLockedOriginal(Long postId, Draft draft, Long userId) {
		Post original = posts.findForUpdateById(postId)
			.orElseThrow(() -> new BusinessException(DraftErrorCode.DRAFT_ORIGINAL_POST_DELETED));
		if (!original.isAuthor(userId)) {
			throw new BusinessException(DraftErrorCode.DRAFT_INVALID_ORIGINAL_POST);
		}
		if (!original.getUpdatedAt().equals(draft.getBasePostUpdatedAt())) {
			throw new BusinessException(DraftErrorCode.DRAFT_ORIGINAL_POST_CHANGED);
		}
	}
}
