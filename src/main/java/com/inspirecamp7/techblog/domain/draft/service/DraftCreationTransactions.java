package com.inspirecamp7.techblog.domain.draft.service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.draft.dto.DraftRequest;
import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse;
import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.entity.DraftEditPreview;
import com.inspirecamp7.techblog.domain.draft.repository.DraftRepository;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.exception.UserErrorCode;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class DraftCreationTransactions {

	private final DraftRepository drafts;
	private final UserRepository users;
	private final DraftHelper helper;
	private final DraftPreviewHelper previews;

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DraftResponse.Saved createOrGet(Long userId, DraftRequest.Create request) {
		// 수정안은 같은 기록을 사용한 선행 저장이 끝난 다음 기존 초안을 조회한다.
		Optional<DraftEditPreview> locked = previews.lockForEdit(userId, request);
		return findSavedDraft(userId, request.requestId())
			.orElseGet(() -> createAndSave(userId, request, locked));
	}

	@Transactional(readOnly = true)
	public Optional<DraftResponse.Saved> findSavedDraft(Long userId, UUID requestId) {
		return drafts.findByUserIdAndRequestId(userId, requestId).map(DraftResponse.Saved::from);
	}

	private DraftResponse.Saved createAndSave(Long userId, DraftRequest.Create request, Optional<DraftEditPreview> locked) {
		User user = users.findById(userId)
			.orElseThrow(() -> new BusinessException(UserErrorCode.USER_NOT_FOUND));
		Category category = helper.findOptionalCategory(request.categoryId());
		Draft draft = request.originalPostId() == null
			? Draft.createNew(user, category, request.title(), request.content(), request.requestId())
			: createEditDraft(user, category, request, locked);

		return DraftResponse.Saved.from(drafts.saveAndFlush(draft));
	}

	private Draft createEditDraft(User user, Category category, DraftRequest.Create request, Optional<DraftEditPreview> locked) {
		Post original = previews.findOwnedPost(user.getId(), request.originalPostId());
		LocalDateTime baseTime = previews.consume(locked, request);
		return Draft.createEdit(user, original, baseTime, category, request.title(), request.content(), request.requestId());
	}
}
