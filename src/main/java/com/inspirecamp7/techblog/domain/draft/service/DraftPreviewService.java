package com.inspirecamp7.techblog.domain.draft.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse;
import com.inspirecamp7.techblog.domain.draft.entity.DraftEditPreview;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.draft.repository.DraftEditPreviewRepository;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DraftPreviewService {

	private static final Duration LIFETIME = Duration.ofMinutes(30);

	private final DraftPreviewHelper helper;
	private final DraftEditPreviewRepository previews;
	private final Clock clock;

	// 편집기와 AI 모두 표시할 내용과 저장 기준을 같은 원문에서 읽는다.
	@Transactional
	public DraftResponse.EditPreview openEdit(Long userId, Long postId) {
		Post post = helper.findOwnedPost(userId, postId);
		LocalDateTime expiresAt = now().plus(LIFETIME);
		DraftEditPreview preview = previews.save(new DraftEditPreview(userId, postId, post.getUpdatedAt(),
			post.getVersion(), expiresAt));
		return new DraftResponse.EditPreview(preview.getRequestId(), postId, preview.getBasePostVersion(),
			preview.getBasePostUpdatedAt(), post.getCategory().getId(), post.getTitle(), post.getContent(),
			preview.getExpiresAt().toInstant(ZoneOffset.UTC));
	}

	@Transactional
	public DraftResponse.RenewedPreview renewEdit(Long userId, UUID requestId) {
		// 최초 저장과 같은 행을 잠근 뒤 시계를 읽어 대기 중 만료된 기록도 거절한다.
		DraftEditPreview preview = previews.findForUpdateByUserIdAndRequestId(userId, requestId)
			.orElseThrow(() -> new BusinessException(DraftErrorCode.DRAFT_EDIT_UNAVAILABLE));
		if (!preview.renewIfActive(now(), LIFETIME)) {
			throw new BusinessException(DraftErrorCode.DRAFT_EDIT_UNAVAILABLE);
		}
		return new DraftResponse.RenewedPreview(requestId, preview.getExpiresAt().toInstant(ZoneOffset.UTC));
	}

	@Scheduled(fixedDelayString = "PT10M", initialDelayString = "PT10M")
	@Transactional
	public void purgeExpired() {
		previews.deleteExpired(now());
	}

	// MariaDB DATETIME(6)에 저장되는 정밀도와 응답의 만료 시각을 일치시킨다.
	private LocalDateTime now() {
		return LocalDateTime.now(clock).truncatedTo(ChronoUnit.MICROS);
	}
}
