package com.inspirecamp7.techblog.domain.draft.service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;
import com.inspirecamp7.techblog.domain.draft.dto.DraftRequest;
import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse;
import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.draft.repository.DraftRepository;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.exception.UserErrorCode;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class DraftCreationTransactions {

	private final DraftRepository draftRepository;
	private final PostRepository postRepository;
	private final UserRepository userRepository;
	private final CategoryRepository categoryRepository;

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DraftResponse.Saved createOrGet(Long userId, DraftRequest.Create request) {
		return findSavedDraft(userId, request.requestId())
			.orElseGet(() -> createAndSave(userId, request));
	}

	@Transactional(readOnly = true)
	public DraftResponse.Saved recoverDuplicateRequest(
		Long userId,
		UUID requestId,
		DataIntegrityViolationException failure
	) {
		if (!isDuplicateRequest(failure)) {
			throw failure;
		}
		return findSavedDraft(userId, requestId).orElseThrow(() -> failure);
	}

	// ===== Helper =====

	private Optional<DraftResponse.Saved> findSavedDraft(Long userId, UUID requestId) {
		return draftRepository.findByUserIdAndRequestId(userId, requestId)
			.map(DraftResponse.Saved::from);
	}

	private DraftResponse.Saved createAndSave(Long userId, DraftRequest.Create request) {
		User user = findUser(userId);
		Category category = findOptionalCategory(request.categoryId());
		Draft draft = request.originalPostId() == null
			? createNewDraft(user, category, request)
			: createEditDraft(user, category, request);

		return DraftResponse.Saved.from(draftRepository.saveAndFlush(draft));
	}

	private Draft createNewDraft(User user, Category category, DraftRequest.Create request) {
		return Draft.createNew(user, category, request.title(), request.content(), request.requestId());
	}

	private Draft createEditDraft(User user, Category category, DraftRequest.Create request) {
		Post originalPost = findOriginalPost(user.getId(), request.originalPostId());
		LocalDateTime baseTime = verifyBasePostUpdatedAt(user.getId(), request);
		return Draft.createEdit(user, originalPost, baseTime, category,
			request.title(), request.content(), request.requestId());
	}

	private LocalDateTime verifyBasePostUpdatedAt(Long userId, DraftRequest.Create request) {
		// TODO AI 연동 후 userId와 requestId로 getMyPostForEdit 당시의 서버 기록을 조회한다.
		// 원문 ID와 기준 시각이 요청과 일치할 때만 서버가 기록한 updatedAt을 반환한다.
		throw new BusinessException(DraftErrorCode.DRAFT_EDIT_UNAVAILABLE);
	}

	private User findUser(Long userId) {
		return userRepository.findById(userId)
			.orElseThrow(() -> new BusinessException(UserErrorCode.USER_NOT_FOUND));
	}

	private Category findOptionalCategory(Long categoryId) {
		if (categoryId == null) {
			return null;
		}
		return categoryRepository.findForPostById(categoryId)
			.orElseThrow(() -> new BusinessException(PostErrorCode.CATEGORY_NOT_FOUND));
	}

	private Post findOriginalPost(Long userId, Long originalPostId) {
		Post originalPost = postRepository.findById(originalPostId)
			.orElseThrow(() -> new BusinessException(PostErrorCode.NOT_FOUND));

		if (!originalPost.isAuthor(userId)) {
			throw new BusinessException(DraftErrorCode.DRAFT_INVALID_ORIGINAL_POST);
		}
		return originalPost;
	}

	private boolean isDuplicateRequest(DataIntegrityViolationException failure) {
		for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
			if (cause instanceof ConstraintViolationException violation) {
				String name = violation.getConstraintName();
				return Draft.USER_REQUEST_CONSTRAINT.equalsIgnoreCase(name)
					|| ("drafts." + Draft.USER_REQUEST_CONSTRAINT).equalsIgnoreCase(name);
			}
		}
		return false;
	}
}
