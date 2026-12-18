package com.inspirecamp7.techblog.domain.draft.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.PostCategoryRepository;
import com.inspirecamp7.techblog.domain.draft.dto.DraftRequest;
import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse;
import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.entity.DraftEditPreview;
import com.inspirecamp7.techblog.domain.draft.entity.DraftKind;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.draft.repository.DraftEditPreviewRepository;
import com.inspirecamp7.techblog.domain.draft.repository.DraftRepository;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.exception.ErrorCode;

@ExtendWith(MockitoExtension.class)
@DisplayName("초안 생성과 중복 요청 복구")
class DraftCreationTransactionsTest {

	private static final Long USER_ID = 7L;
	private static final Long POST_ID = 15L;
	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T01:00:00Z"), ZoneOffset.UTC);
	private static final LocalDateTime BASE_TIME = LocalDateTime.parse("2026-12-17T09:40:00.123456");
	private final UUID requestId = UUID.randomUUID();
	private final DraftResponse.Saved saved = new DraftResponse.Saved(
		42L, DraftKind.NEW, 0L, LocalDateTime.of(2026, 12, 17, 10, 5));

	@Mock DraftRepository drafts;
	@Mock PostRepository posts;
	@Mock UserRepository users;
	@Mock PostCategoryRepository categories;
	@Mock User user;
	@Mock DraftEditPreviewRepository previews;
	private DraftCreationHelper creation;

	@BeforeEach
	void setUp() {
		var previewHelper = new DraftPreviewHelper(posts, previews, CLOCK);
		var factory = new DraftFactory(users, new DraftHelper(categories, drafts, posts), previewHelper);
		var transactions = new DraftCreationTransactions(drafts, factory, previewHelper);
		creation = new DraftCreationHelper(transactions);
	}

	@Test
	@DisplayName("카테고리 없이 새 글을 한 번 저장하고 발급된 초안 ID, 버전, 수정 시각을 반환한다")
	void savesNewDraftOnceAndReturnsGeneratedValues() {
		givenUser();
		Draft persisted = savedDraft();
		when(drafts.saveAndFlush(any(Draft.class))).thenReturn(persisted);

		assertThat(creation.create(USER_ID, newRequest(null))).isEqualTo(saved);

		Draft draft = capturedDraft();
		assertThat(draft.getKind()).isEqualTo(DraftKind.NEW);
		assertThat(draft.getUser()).isSameAs(user);
		assertThat(draft.getRequestId()).isEqualTo(requestId);
		assertThat(draft.getTitle()).isEqualTo("제목");
		assertThat(draft.getContent()).isEqualTo("본문");
		assertThat(draft.getCategory()).isNull();
		assertThat(draft.getOriginalPost()).isNull();
		assertThat(draft.getBasePostUpdatedAt()).isNull();
		assertThat(draft.getBasePostVersion()).isNull();
		verifyNoInteractions(categories, posts, previews);
	}

	@Test
	@DisplayName("선택한 카테고리를 새 초안에 연결한다")
	void usesSelectedCategory() {
		Category category = new Category("Java");
		givenUser();
		when(categories.findById(3L)).thenReturn(Optional.of(category));
		when(drafts.saveAndFlush(any(Draft.class))).thenAnswer(call -> call.getArgument(0));

		creation.create(USER_ID, newRequest(3L));

		assertThat(capturedDraft().getCategory()).isSameAs(category);
	}

	@Test
	@DisplayName("선택한 카테고리가 삭제되었으면 초안을 저장하지 않는다")
	void rejectsDeletedCategoryBeforeSaving() {
		givenUser();

		assertRejected(newRequest(3L), PostErrorCode.CATEGORY_NOT_FOUND);
	}

	@Test
	@DisplayName("같은 사용자가 같은 요청을 재시도하면 다른 엔티티를 조회하지 않고 기존 초안을 반환한다")
	void returnsExistingDraftBeforeLookingUpOtherEntities() {
		Draft existing = savedDraft();
		when(drafts.findByUserIdAndRequestId(USER_ID, requestId)).thenReturn(Optional.of(existing));

		assertThat(creation.create(USER_ID, newRequest(3L))).isEqualTo(saved);

		verifyNoInteractions(users, categories, posts);
		verify(drafts, never()).saveAndFlush(any());
	}

	@Test
	@DisplayName("수정안은 원문을 변경하지 않고 조회 당시의 마이크로초 시각을 저장하며 기록을 소비한다")
	void savesVerifiedEdit() {
		Post original = givenOwnedPost();
		var preview = givenPreview(POST_ID, BASE_TIME, 1);
		when(drafts.saveAndFlush(any(Draft.class))).thenAnswer(call -> call.getArgument(0));

		var result = creation.create(USER_ID, editRequest());

		Draft draft = capturedDraft();
		assertThat(result.kind()).isEqualTo(DraftKind.EDIT);
		assertThat(draft.getOriginalPost()).isSameAs(original);
		assertThat(draft.getBasePostUpdatedAt()).isEqualTo(BASE_TIME);
		assertThat(draft.getBasePostVersion()).isEqualTo(3L);
		assertThat(original.getContent()).isEqualTo("원문");
		verify(previews).delete(preview);
	}

	@Test
	@DisplayName("기록이 없어도 같은 수정안을 이미 저장했으면 그 초안을 반환한다")
	void retriesConsumedPreview() {
		var existing = savedDraft();
		when(existing.getKind()).thenReturn(DraftKind.EDIT);
		when(drafts.findByUserIdAndRequestId(USER_ID, requestId)).thenReturn(Optional.of(existing));

		assertThat(creation.create(USER_ID, editRequest()).draftId()).isEqualTo(saved.draftId());

		verifyNoInteractions(users, posts);
		verify(drafts, never()).saveAndFlush(any());
	}

	@Test
	@DisplayName("본인 글이어도 사용자와 요청 UUID에 해당하는 기록이 없으면 거부한다")
	void rejectsMissingPreview() {
		givenOwnedPost();
		assertRejected(editRequest(), DraftErrorCode.DRAFT_EDIT_UNAVAILABLE);
		verify(previews).findForUpdateByUserIdAndRequestId(USER_ID, requestId);
	}

	@Test
	@DisplayName("미리보기와 원문 ID가 다르면 거부한다")
	void rejectsDifferentOriginal() {
		givenOwnedPost();
		givenPreview(POST_ID + 1, BASE_TIME, 1);
		assertRejected(editRequest(), DraftErrorCode.DRAFT_EDIT_UNAVAILABLE);
	}

	@Test
	@DisplayName("기준 시각이 1마이크로초라도 다르면 거부한다")
	void rejectsDifferentTimestamp() {
		givenOwnedPost();
		givenPreview(POST_ID, BASE_TIME.plusNanos(1_000), 1);
		assertRejected(editRequest(), DraftErrorCode.DRAFT_EDIT_UNAVAILABLE);
	}

	@ParameterizedTest(name = "[{index}] 만료까지 {0}초")
	@ValueSource(ints = {0, -1})
	@DisplayName("정리 작업 전에 만료 시각에 도달했어도 저장할 수 없다")
	void rejectsExpiredPreview(int seconds) {
		givenOwnedPost();
		givenPreview(POST_ID, BASE_TIME, seconds);
		assertRejected(editRequest(), DraftErrorCode.DRAFT_EDIT_UNAVAILABLE);
	}

	@Test
	@DisplayName("다른 사용자의 글이면 미리보기 소비 전에 수정안을 거부한다")
	void rejectsOtherAuthor() {
		givenUser();
		when(posts.findForDraftById(POST_ID)).thenReturn(Optional.of(mock(Post.class)));
		assertRejected(editRequest(), DraftErrorCode.DRAFT_INVALID_ORIGINAL_POST);
	}

	@Test
	@DisplayName("삭제된 글의 수정안은 저장하지 않는다")
	void rejectsDeletedPost() {
		givenUser();
		assertRejected(editRequest(), PostErrorCode.NOT_FOUND);
	}

	@DisplayName("동시 요청으로 유일 제약조건이 충돌하면 먼저 저장된 초안을 반환한다")
	@ParameterizedTest(name = "[{index}] 제약조건 이름이 {0}인 경우")
	@ValueSource(strings = {"uk_drafts_user_request", "drafts.uk_drafts_user_request"})
	void returnsWinningDraftAfterConcurrentInsert(String constraint) {
		givenConcurrentInsert(constraint, savedDraft());

		assertThat(creation.create(USER_ID, newRequest(null))).isEqualTo(saved);

		verify(drafts, times(2)).findByUserIdAndRequestId(USER_ID, requestId);
		verify(drafts).saveAndFlush(any());
	}

	@Test
	@DisplayName("유일 제약 충돌 후 재조회하기 전에 초안이 변경되면 최신 버전을 반환하지 않는다")
	void rejectsEditedWinnerAfterConcurrentInsert() {
		Draft winner = mock(Draft.class);
		when(winner.getVersion()).thenReturn(1L);
		givenConcurrentInsert(Draft.USER_REQUEST_CONSTRAINT, winner);

		assertThatThrownBy(() -> creation.create(USER_ID, newRequest(null)))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(DraftErrorCode.DRAFT_VERSION_CONFLICT);
		verify(drafts, times(2)).findByUserIdAndRequestId(USER_ID, requestId);
	}

	@Test
	@DisplayName("중복 요청 충돌 후 기존 초안이 사라졌으면 원래 예외를 다시 던진다")
	void rethrowsOriginalFailureIfWinningDraftIsGone() {
		assertUnrecoverable(Draft.USER_REQUEST_CONSTRAINT, 2);
	}

	@Test
	@DisplayName("다른 제약조건 위반은 초안을 재조회하지 않고 원래 예외를 다시 던진다")
	void doesNotRecoverOtherConstraints() {
		assertUnrecoverable("uk_drafts_user_request_other", 1);
	}

	private void givenUser() {
		when(users.findById(USER_ID)).thenReturn(Optional.of(user));
	}

	private void givenConcurrentInsert(String constraint, Draft winner) {
		givenUser();
		when(drafts.findByUserIdAndRequestId(USER_ID, requestId))
			.thenReturn(Optional.empty()).thenReturn(Optional.of(winner));
		when(drafts.saveAndFlush(any(Draft.class))).thenThrow(duplicateKey(constraint));
	}

	private Post givenOwnedPost() {
		givenUser();
		when(user.getId()).thenReturn(USER_ID);
		Post post = new Post(user, new Category("Java"), "원제", "원문");
		when(posts.findForDraftById(POST_ID)).thenReturn(Optional.of(post));
		return post;
	}

	private DraftEditPreview givenPreview(Long postId, LocalDateTime baseTime, int expiresInSeconds) {
		var preview = new DraftEditPreview(USER_ID, postId, baseTime, 3L,
			LocalDateTime.now(CLOCK).plusSeconds(expiresInSeconds));
		when(previews.findForUpdateByUserIdAndRequestId(USER_ID, requestId)).thenReturn(Optional.of(preview));
		return preview;
	}

	private void assertRejected(DraftRequest.Create request, ErrorCode code) {
		assertThatThrownBy(() -> creation.create(USER_ID, request))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(code);
		verify(drafts, never()).saveAndFlush(any());
		verify(previews, never()).delete(any());
	}

	private void assertUnrecoverable(String constraint, int lookups) {
		givenUser();
		var failure = duplicateKey(constraint);
		when(drafts.saveAndFlush(any(Draft.class))).thenThrow(failure);
		assertThatThrownBy(() -> creation.create(USER_ID, newRequest(null))).isSameAs(failure);
		verify(drafts, times(lookups)).findByUserIdAndRequestId(USER_ID, requestId);
	}

	private DraftRequest.Create newRequest(Long categoryId) {
		return new DraftRequest.Create(requestId, null, null, categoryId, "제목", "본문");
	}

	private DraftRequest.Create editRequest() {
		return new DraftRequest.Create(requestId, POST_ID, BASE_TIME,
			null, "수정 제목", "수정 본문");
	}

	private Draft savedDraft() {
		Draft draft = mock(Draft.class);
		when(draft.getId()).thenReturn(saved.draftId());
		when(draft.getKind()).thenReturn(saved.kind());
		when(draft.getVersion()).thenReturn(saved.version());
		when(draft.getUpdatedAt()).thenReturn(saved.updatedAt());
		return draft;
	}

	private Draft capturedDraft() {
		ArgumentCaptor<Draft> captor = ArgumentCaptor.forClass(Draft.class);
		verify(drafts).saveAndFlush(captor.capture());
		return captor.getValue();
	}

	private DataIntegrityViolationException duplicateKey(String constraint) {
		var violation = new ConstraintViolationException("duplicate key", new SQLException("duplicate", "23000", 1062),
			ConstraintViolationException.ConstraintKind.UNIQUE, constraint);
		return new DataIntegrityViolationException("insert failed", violation);
	}
}
