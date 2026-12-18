package com.inspirecamp7.techblog.domain.draft.dto;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;

import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.entity.DraftKind;
import com.inspirecamp7.techblog.domain.draft.repository.DraftRepository.SummaryRow;

public class DraftResponse {

	public record EditPreview(
		UUID requestId,
		Long originalPostId,
		Long postVersion,
		LocalDateTime basePostUpdatedAt,
		Long categoryId,
		String title,
		String content,
		Instant expiresAt
	) {
	}

	public record RenewedPreview(UUID requestId, Instant expiresAt) {
	}

	public record Saved(
		Long draftId,
		DraftKind kind,
		Long version,
		LocalDateTime updatedAt
	) {

		public static Saved from(Draft draft) {
			return new Saved(
				draft.getId(),
				draft.getKind(),
				draft.getVersion(),
				draft.getUpdatedAt()
			);
		}
	}

	public record Summary(
		Long draftId,
		DraftKind kind,
		Long originalPostId,
		Long categoryId,
		String title,
		Long version,
		LocalDateTime updatedAt
	) {

		public static Summary from(SummaryRow row) {
			return new Summary(row.getId(), row.getKind(), row.getOriginalPostId(), row.getCategoryId(),
				row.getTitle().isBlank() ? "제목 없음" : row.getTitle(), row.getVersion(), row.getUpdatedAt());
		}
	}

	public record PageData(
		List<Summary> content,
		int page,
		int size,
		long totalElements,
		int totalPages,
		boolean first,
		boolean last
	) {
		public static PageData from(Page<Summary> page) {
			return new PageData(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(),
				page.getTotalPages(), page.isFirst(), page.isLast());
		}
	}

	public record Detail(
		Long draftId,
		DraftKind kind,
		Long originalPostId,
		LocalDateTime basePostUpdatedAt,
		Long categoryId,
		String title,
		String content,
		Long version,
		LocalDateTime createdAt,
		LocalDateTime updatedAt
	) {

		public static Detail from(Draft draft) {
			return new Detail(
				draft.getId(),
				draft.getKind(),
				draft.getOriginalPost() == null
					? null : draft.getOriginalPost().getId(),
				draft.getBasePostUpdatedAt(),
				draft.getCategory() == null
					? null : draft.getCategory().getId(),
				draft.getTitle(),
				draft.getContent(),
				draft.getVersion(),
				draft.getCreatedAt(),
				draft.getUpdatedAt()
			);
		}
	}

	public record Published(
		Long postId
	) {
	}
}
