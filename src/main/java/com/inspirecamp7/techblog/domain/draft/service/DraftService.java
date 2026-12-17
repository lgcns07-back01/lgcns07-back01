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
	private final DraftPublishHelper publisher;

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
	public DraftResponse.Published publish(Long draftId, Long userId, @NotNull @Valid DraftRequest.Publish request) {
		Draft draft = helper.lockForPublish(draftId, userId, request.version());
		Long postId = publisher.publish(draft, userId);
		draftRepository.delete(draft);
		return new DraftResponse.Published(postId);
	}
}
