package com.inspirecamp7.techblog.domain.draft.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse;
import com.inspirecamp7.techblog.domain.draft.entity.DraftEditPreview;
import com.inspirecamp7.techblog.domain.draft.repository.DraftEditPreviewRepository;
import com.inspirecamp7.techblog.domain.post.entity.Post;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DraftPreviewService {

	private static final Duration LIFETIME = Duration.ofMinutes(30);

	private final DraftPreviewHelper helper;
	private final DraftEditPreviewRepository previews;
	private final Clock clock;

	// 모델이 읽을 내용과 기준 시각은 반드시 같은 원문 조회에서 가져온다.
	@Transactional
	public DraftResponse.EditPreview openEdit(Long userId, Long postId) {
		Post post = helper.findOwnedPost(userId, postId);
		LocalDateTime expiresAt = LocalDateTime.now(clock).plus(LIFETIME);
		DraftEditPreview preview = previews.save(new DraftEditPreview(userId, postId, post.getUpdatedAt(),
			post.getVersion(), expiresAt));
		return new DraftResponse.EditPreview(preview.getRequestId(), postId, preview.getBasePostUpdatedAt(),
			post.getTitle(), post.getContent());
	}

	@Scheduled(fixedDelayString = "PT10M", initialDelayString = "PT10M")
	@Transactional
	public void purgeExpired() {
		previews.deleteExpired(LocalDateTime.now(clock));
	}
}
