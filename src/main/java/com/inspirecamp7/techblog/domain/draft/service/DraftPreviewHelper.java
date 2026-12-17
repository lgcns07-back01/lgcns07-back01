package com.inspirecamp7.techblog.domain.draft.service;

import org.springframework.stereotype.Component;

import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class DraftPreviewHelper {

	private final PostRepository posts;

	Post findOwnedPost(Long userId, Long postId) {
		Post post = posts.findById(postId)
			.orElseThrow(() -> new BusinessException(PostErrorCode.NOT_FOUND));
		if (!post.isAuthor(userId)) {
			throw new BusinessException(DraftErrorCode.DRAFT_INVALID_ORIGINAL_POST);
		}
		return post;
	}
}
