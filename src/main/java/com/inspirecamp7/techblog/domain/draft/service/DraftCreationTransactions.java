package com.inspirecamp7.techblog.domain.draft.service;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.inspirecamp7.techblog.domain.draft.dto.DraftRequest;
import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse;
import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.entity.DraftEditPreview;
import com.inspirecamp7.techblog.domain.draft.repository.DraftRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class DraftCreationTransactions {

	private static final long INITIAL_VERSION = 0L;

	private final DraftRepository drafts;
	private final DraftFactory factory;
	private final DraftPreviewHelper previews;

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DraftResponse.Saved createOrGet(Long userId, DraftRequest.Create request) {
		// 수정안은 같은 기록을 사용한 선행 저장이 끝난 다음 기존 초안을 조회한다.
		Optional<DraftEditPreview> locked = previews.lockForEdit(userId, request);
		return findSavedDraft(userId, request.requestId())
			.orElseGet(() -> save(factory.create(userId, request, locked)));
	}

	@Transactional(readOnly = true)
	public Optional<DraftResponse.Saved> findSavedDraft(Long userId, UUID requestId) {
		return drafts.findByUserIdAndRequestId(userId, requestId).map(draft -> {
			// 최초 저장 응답으로 다른 세션이 수정한 버전을 발행할 수 없도록 한다.
			DraftHelper.validateVersion(draft.getVersion(), INITIAL_VERSION);
			return DraftResponse.Saved.from(draft);
		});
	}

	private DraftResponse.Saved save(Draft draft) {
		return DraftResponse.Saved.from(drafts.saveAndFlush(draft));
	}
}
