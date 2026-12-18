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
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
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
	private static final UUID REQUEST_ID = UUID.randomUUID();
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
		Category category = mock(Category.class);
		when(category.getId()).thenReturn(9L);
		when(post.getCategory()).thenReturn(category);
		when(post.isAuthor(USER_ID)).thenReturn(true);
		when(post.getUpdatedAt()).thenReturn(baseTime);
		when(post.getVersion()).thenReturn(3L);
		when(post.getTitle()).thenReturn("제목");
		when(post.getContent()).thenReturn("원문");
		when(previews.save(any(DraftEditPreview.class))).thenAnswer(call -> call.getArgument(0));

		var result = service.openEdit(USER_ID, POST_ID);

		assertThat(result.originalPostId()).isEqualTo(POST_ID);
		assertThat(result.postVersion()).isEqualTo(3L);
		assertThat(result.categoryId()).isEqualTo(9L);
		assertThat(result.expiresAt()).isEqualTo(Instant.parse("2026-12-17T01:30:00Z"));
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
	@DisplayName("연장하면 원문을 다시 읽지 않고 잠근 기록의 만료만 현재 시각부터 30분으로 변경한다")
	void renewsOnlyTheExpiry() {
		var base = LocalDateTime.parse("2026-12-16T09:40:00.123456");
		var preview = new DraftEditPreview(USER_ID, POST_ID, base, 0L, LocalDateTime.now(CLOCK).plusMinutes(1));
		when(previews.findForUpdateByUserIdAndRequestId(USER_ID, REQUEST_ID)).thenReturn(Optional.of(preview));

		var renewed = service.renewEdit(USER_ID, REQUEST_ID);

		assertThat(renewed.requestId()).isEqualTo(REQUEST_ID);
		assertThat(renewed.expiresAt()).isEqualTo(Instant.parse("2026-12-17T01:30:00Z"));
		assertThat(preview.getExpiresAt()).isEqualTo(LocalDateTime.now(CLOCK).plusMinutes(30));
		assertThat(preview.getBasePostUpdatedAt()).isEqualTo(base);
		assertThat(preview.getBasePostVersion()).isZero();
		verifyNoInteractions(posts);
	}

	@ParameterizedTest
	@ValueSource(ints = {0, -1, -3600})
	@DisplayName("만료 시각에 도달한 기록은 정리 작업 전에도 다시 연장할 수 없다")
	void rejectsExpiredRenewal(int seconds) {
		var expiresAt = LocalDateTime.now(CLOCK).plusSeconds(seconds);
		var preview = new DraftEditPreview(USER_ID, POST_ID, expiresAt.minusHours(1), 0L, expiresAt);
		when(previews.findForUpdateByUserIdAndRequestId(USER_ID, REQUEST_ID)).thenReturn(Optional.of(preview));

		assertThatThrownBy(() -> service.renewEdit(USER_ID, REQUEST_ID))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(DraftErrorCode.DRAFT_EDIT_UNAVAILABLE);
		assertThat(preview.getExpiresAt()).isEqualTo(expiresAt);
		verifyNoInteractions(posts);
	}

	@Test
	@DisplayName("이미 소비했거나 본인 소유가 아닌 UUID로 연장을 요청하면 재발급하지 않는다")
	void rejectsMissingRenewal() {
		assertThatThrownBy(() -> service.renewEdit(USER_ID, REQUEST_ID))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(DraftErrorCode.DRAFT_EDIT_UNAVAILABLE);
		verify(previews).findForUpdateByUserIdAndRequestId(USER_ID, REQUEST_ID);
		verifyNoInteractions(posts);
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
