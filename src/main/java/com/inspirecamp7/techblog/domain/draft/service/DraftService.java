package com.inspirecamp7.techblog.domain.draft.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import com.inspirecamp7.techblog.domain.draft.dto.DraftRequest;
import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse;
import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.repository.DraftRepository;
import com.inspirecamp7.techblog.domain.post.entity.Post;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;

@Service
@Validated
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DraftService {

	private final DraftRepository draftRepository;
	private final DraftCreationHelper creationHelper;
	private final DraftHelper helper;

	// AI도 이 진입점에서 DTO 검증을 거친다. 저장 트랜잭션이 롤백된 뒤에만 재조회한다.
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	public DraftResponse.Saved create(Long userId, @NotNull @Valid DraftRequest.Create request) {
		return creationHelper.create(userId, request);
	}

	public DraftResponse.PageData getDrafts(Long userId, int page, int size) {
		return DraftResponse.PageData.from(draftRepository.findSummariesByUserId(userId, helper.pageRequest(page, size))
			.map(DraftResponse.Summary::from));
	}

	public DraftResponse.Detail getDraft(Long draftId, Long userId) {
		return DraftResponse.Detail.from(helper.findOwnedDraft(draftId, userId));
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DraftResponse.Saved update(Long draftId, Long userId, @NotNull @Valid DraftRequest.Update request) {
		Draft draft = helper.findForChange(draftId, userId, request.version());
		draft.update(helper.findOptionalCategory(request.categoryId()), request.title(), request.content());
		helper.flushChanges();
		return DraftResponse.Saved.from(draft);
	}

	@Transactional
	public void delete(Long draftId, Long userId, @NotNull @PositiveOrZero Long version) {
		Draft draft = helper.findForChange(draftId, userId, version);
		draftRepository.delete(draft);
		helper.flushChanges();
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DraftResponse.Published publish(Long draftId, Long userId, DraftRequest.Publish request) {
		// TODO 본인 초안을 잠금 조회하고 버전과 발행 필수값 검증
		// TODO 수정안은 원문을 잠금 조회한 뒤 validateOriginalPostForPublish 호출
		// TODO PostService로 등록 또는 수정하고 같은 트랜잭션에서 초안 삭제
		throw new UnsupportedOperationException("초안 발행 미구현");
	}

	private void validateOriginalPostForPublish(Draft draft, Post lockedOriginalPost) {
		// TODO 원문 삭제 여부와 소유권을 확인하고 저장된 기준 시각과 잠근 원문의 updatedAt 비교
		// TODO 삭제 또는 변경 시 각각 DRAFT_ORIGINAL_POST_DELETED, DRAFT_ORIGINAL_POST_CHANGED 처리
		throw new UnsupportedOperationException("발행 전 원문 검증 미구현");
	}
}
