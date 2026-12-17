package com.inspirecamp7.techblog.domain.draft.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.inspirecamp7.techblog.domain.draft.dto.DraftRequest;
import com.inspirecamp7.techblog.domain.draft.entity.DraftEditPreview;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.draft.repository.DraftEditPreviewRepository;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class DraftPreviewHelper {

	private final PostRepository posts;
	private final DraftEditPreviewRepository previews;
	private final Clock clock;

	Post findOwnedPost(Long userId, Long postId) {
		Post post = posts.findForDraftById(postId)
			.orElseThrow(() -> new BusinessException(PostErrorCode.NOT_FOUND));
		if (!post.isAuthor(userId)) {
			throw new BusinessException(DraftErrorCode.DRAFT_INVALID_ORIGINAL_POST);
		}
		return post;
	}

	Optional<DraftEditPreview> lockForEdit(Long userId, DraftRequest.Create request) {
		if (request.originalPostId() == null) {
			return Optional.empty();
		}
		return previews.findForUpdateByUserIdAndRequestId(userId, request.requestId());
	}

	LocalDateTime consume(Optional<DraftEditPreview> locked, DraftRequest.Create request) {
		DraftEditPreview preview = locked
			.filter(row -> row.matches(request.originalPostId(), request.basePostUpdatedAt(), LocalDateTime.now(clock)))
			.orElseThrow(() -> new BusinessException(DraftErrorCode.DRAFT_EDIT_UNAVAILABLE));

		previews.delete(preview);
		return preview.getBasePostUpdatedAt();
	}
}
