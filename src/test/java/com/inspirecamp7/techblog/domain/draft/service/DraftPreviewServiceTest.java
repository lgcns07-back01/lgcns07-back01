package com.inspirecamp7.techblog.domain.draft.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.inspirecamp7.techblog.domain.draft.entity.DraftEditPreview;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.draft.repository.DraftEditPreviewRepository;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.exception.ErrorCode;

@ExtendWith(MockitoExtension.class)
@DisplayName("수정용 원문 미리보기")
class DraftPreviewServiceTest {

	private static final Long USER_ID = 7L;
	private static final Long POST_ID = 15L;
	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T01:00:00Z"), ZoneOffset.UTC);

	@Mock PostRepository posts;
	@Mock DraftEditPreviewRepository previews;
	private DraftPreviewService service;

	@BeforeEach
	void setUp() {
		service = new DraftPreviewService(new DraftPreviewHelper(posts, previews, CLOCK), previews, CLOCK);
	}

	@Test
	@DisplayName("본인 글에서 읽은 제목과 본문을 반환하고 같은 원문의 수정 시각을 30분간 보관한다")
	void recordsTheVersionReadForEditing() {
		LocalDateTime baseTime = LocalDateTime.parse("2026-12-17T09:40:00.123456");
		Post post = givenPost();
		when(post.isAuthor(USER_ID)).thenReturn(true);
		when(post.getUpdatedAt()).thenReturn(baseTime);
		when(post.getVersion()).thenReturn(3L);
		when(post.getTitle()).thenReturn("제목");
		when(post.getContent()).thenReturn("원문");
		when(previews.save(any(DraftEditPreview.class))).thenAnswer(call -> call.getArgument(0));

		var result = service.openEdit(USER_ID, POST_ID);

		assertThat(result.title()).isEqualTo("제목");
		assertThat(result.content()).isEqualTo("원문");
		assertThat(result.basePostUpdatedAt()).isEqualTo(baseTime);
		var captor = ArgumentCaptor.forClass(DraftEditPreview.class);
		verify(previews).save(captor.capture());
		var preview = captor.getValue();
		assertThat(preview.getUserId()).isEqualTo(USER_ID);
		assertThat(preview.getOriginalPostId()).isEqualTo(POST_ID);
		assertThat(preview.getBasePostVersion()).isEqualTo(3L);
		assertThat(preview.getExpiresAt()).isEqualTo(LocalDateTime.now(CLOCK).plusMinutes(30));
		verify(posts).findForDraftById(POST_ID);
	}

	@Test
	@DisplayName("타인의 원문은 미리보기를 발급하지 않는다")
	void rejectsAnotherAuthor() {
		givenPost();
		assertRejected(DraftErrorCode.DRAFT_INVALID_ORIGINAL_POST);
	}

	@Test
	@DisplayName("삭제된 글은 미리보기를 발급하지 않는다")
	void rejectsMissingPost() {
		assertRejected(PostErrorCode.NOT_FOUND);
	}

	@Test
	@DisplayName("정리 작업은 현재 UTC 시각까지 만료된 기록만 삭제한다")
	void purgesExpiredRecords() {
		service.purgeExpired();
		verify(previews).deleteExpired(LocalDateTime.now(CLOCK));
	}

	private Post givenPost() {
		Post post = mock(Post.class);
		when(posts.findForDraftById(POST_ID)).thenReturn(Optional.of(post));
		return post;
	}

	private void assertRejected(ErrorCode code) {
		assertThatThrownBy(() -> service.openEdit(USER_ID, POST_ID))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(code);
		verifyNoInteractions(previews);
	}
}
