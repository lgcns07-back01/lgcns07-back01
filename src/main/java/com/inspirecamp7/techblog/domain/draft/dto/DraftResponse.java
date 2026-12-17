package com.inspirecamp7.techblog.domain.draft.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.entity.DraftKind;

public class DraftResponse {

	public record EditPreview(
		UUID requestId,
		Long originalPostId,
		LocalDateTime basePostUpdatedAt,
		String title,
		String content
	) {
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

		public static Summary from(Draft draft) {
			return new Summary(
				draft.getId(),
				draft.getKind(),
				draft.getOriginalPost() == null
					? null : draft.getOriginalPost().getId(),
				draft.getCategory() == null
					? null : draft.getCategory().getId(),
				draft.getTitle().isBlank()
					? "제목 없음" : draft.getTitle(),
				draft.getVersion(),
				draft.getUpdatedAt()
			);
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
