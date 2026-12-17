package com.inspirecamp7.techblog.domain.draft.service;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.draft.dto.DraftRequest;
import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.entity.DraftEditPreview;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.exception.UserErrorCode;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class DraftFactory {

	private final UserRepository users;
	private final DraftHelper helper;
	private final DraftPreviewHelper previews;

	Draft create(Long userId, DraftRequest.Create request, Optional<DraftEditPreview> locked) {
		User user = users.findById(userId)
			.orElseThrow(() -> new BusinessException(UserErrorCode.USER_NOT_FOUND));
		Category category = helper.findOptionalCategory(request.categoryId());
		if (request.originalPostId() == null) {
			return Draft.createNew(user, category, request.title(), request.content(), request.requestId());
		}

		Post original = previews.findOwnedPost(userId, request.originalPostId());
		DraftEditPreview preview = previews.consume(locked, request);
		return Draft.createEdit(user, original, preview.getBasePostUpdatedAt(), preview.getBasePostVersion(),
			category, request.title(), request.content(), request.requestId());
	}
}
