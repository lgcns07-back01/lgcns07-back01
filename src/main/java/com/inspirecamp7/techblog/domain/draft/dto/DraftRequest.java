package com.inspirecamp7.techblog.domain.draft.dto;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public class DraftRequest {

	public record OpenEdit(@NotNull @Positive Long postId) {
	}

	public record Create(

		@NotNull
		UUID requestId,

		@Positive
		Long originalPostId,

		LocalDateTime basePostUpdatedAt,

		@Positive
		Long categoryId,

		@Size(max = 255)
		String title,

		String content

	) {

		@AssertTrue(message = "제목과 본문 중 하나 이상 입력해야 합니다.")
		public boolean isTitleOrContentPresent() {
			return hasText(title) || hasText(content);
		}

		@AssertTrue(message = "원본 게시글 ID와 기준 수정 시각은 함께 입력해야 합니다.")
		public boolean isOriginalPostValid() {
			return (originalPostId == null)
				== (basePostUpdatedAt == null);
		}
	}

	public record Update(

		@Positive
		Long categoryId,

		@Size(max = 255)
		String title,

		String content,

		@NotNull
		@PositiveOrZero
		Long version

	) {

		@AssertTrue(message = "제목과 본문 중 하나 이상 입력해야 합니다.")
		public boolean isTitleOrContentPresent() {
			return hasText(title) || hasText(content);
		}
	}

	public record Publish(

		@NotNull
		@PositiveOrZero
		Long version

	) {
	}

	private static boolean hasText(String value) {
		return value != null && !value.isBlank();
	}
}
