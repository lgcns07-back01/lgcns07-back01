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
import java.time.LocalDateTime;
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
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;
import com.inspirecamp7.techblog.domain.draft.dto.DraftRequest;
import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse;
import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.entity.DraftKind;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.draft.repository.DraftRepository;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;

@ExtendWith(MockitoExtension.class)
@DisplayName("초안 생성과 중복 요청 복구")
class DraftCreationTransactionsTest {

	private static final Long USER_ID = 7L;
	private static final Long POST_ID = 15L;
	private final UUID requestId = UUID.randomUUID();
	private final DraftResponse.Saved saved = new DraftResponse.Saved(
		42L, DraftKind.NEW, 0L, LocalDateTime.of(2026, 12, 17, 10, 5));

	@Mock DraftRepository drafts;
	@Mock PostRepository posts;
	@Mock UserRepository users;
	@Mock CategoryRepository categories;
	@Mock User user;
	@InjectMocks DraftCreationTransactions transactions;
	private DraftService service;

	@BeforeEach
	void setUp() {
		service = new DraftService(drafts, transactions);
	}

	@Test
	@DisplayName("카테고리 없이 새 글을 한 번 저장하고 발급된 초안 ID, 버전, 수정 시각을 반환한다")
	void savesNewDraftOnceAndReturnsGeneratedValues() {
		when(users.findById(USER_ID)).thenReturn(Optional.of(user));
		Draft persisted = savedDraft();
		when(drafts.saveAndFlush(any(Draft.class))).thenReturn(persisted);

		assertThat(service.create(USER_ID, newRequest(null))).isEqualTo(saved);

		Draft draft = capturedDraft();
		assertThat(draft.getKind()).isEqualTo(DraftKind.NEW);
		assertThat(draft.getUser()).isSameAs(user);
		assertThat(draft.getRequestId()).isEqualTo(requestId);
		assertThat(draft.getTitle()).isEqualTo("제목");
		assertThat(draft.getContent()).isEqualTo("본문");
		assertThat(draft.getCategory()).isNull();
		assertThat(draft.getOriginalPost()).isNull();
		assertThat(draft.getBasePostUpdatedAt()).isNull();
		verifyNoInteractions(categories, posts);
	}

	@Test
	@DisplayName("선택한 카테고리를 새 초안에 연결한다")
	void usesSelectedCategory() {
		Category category = new Category("Java");
		when(users.findById(USER_ID)).thenReturn(Optional.of(user));
		when(categories.findForPostById(3L)).thenReturn(Optional.of(category));
		when(drafts.saveAndFlush(any(Draft.class))).thenAnswer(call -> call.getArgument(0));

		service.create(USER_ID, newRequest(3L));

		assertThat(capturedDraft().getCategory()).isSameAs(category);
	}

	@Test
	@DisplayName("선택한 카테고리가 삭제되었으면 초안을 저장하지 않는다")
	void rejectsDeletedCategoryBeforeSaving() {
		when(users.findById(USER_ID)).thenReturn(Optional.of(user));

		assertThatThrownBy(() -> service.create(USER_ID, newRequest(3L)))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(PostErrorCode.CATEGORY_NOT_FOUND);
		verify(drafts, never()).saveAndFlush(any());
	}

	@Test
	@DisplayName("같은 사용자가 같은 요청을 재시도하면 다른 엔티티를 조회하지 않고 기존 초안을 반환한다")
	void returnsExistingDraftBeforeLookingUpOtherEntities() {
		Draft existing = savedDraft();
		when(drafts.findByUserIdAndRequestId(USER_ID, requestId)).thenReturn(Optional.of(existing));

		assertThat(service.create(USER_ID, newRequest(3L))).isEqualTo(saved);

		verifyNoInteractions(users, categories, posts);
		verify(drafts, never()).saveAndFlush(any());
	}

	@Test
	@DisplayName("원문 수정 시각을 검증할 수 없으면 본인 글도 수정안을 저장하지 않고 원문을 유지한다")
	void blocksOwnedEditUntilServerCanVerifyOriginalTimestamp() {
		when(user.getId()).thenReturn(USER_ID);
		Post original = new Post(user, new Category("Java"), "원제", "원문");
		when(users.findById(USER_ID)).thenReturn(Optional.of(user));
		when(posts.findById(POST_ID)).thenReturn(Optional.of(original));

		assertThatThrownBy(() -> service.create(USER_ID, editRequest()))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(DraftErrorCode.DRAFT_EDIT_UNAVAILABLE);
		assertThat(original.getTitle()).isEqualTo("원제");
		assertThat(original.getContent()).isEqualTo("원문");
		verify(drafts, never()).saveAndFlush(any());
	}

	@Test
	@DisplayName("다른 사용자의 글이면 원문 수정 시각을 검증하기 전에 수정안을 거부한다")
	void checksOwnershipBeforeVerifyingOriginalTimestamp() {
		when(user.getId()).thenReturn(USER_ID);
		when(users.findById(USER_ID)).thenReturn(Optional.of(user));
		Post original = mock(Post.class);
		when(posts.findById(POST_ID)).thenReturn(Optional.of(original));

		assertThatThrownBy(() -> service.create(USER_ID, editRequest()))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(DraftErrorCode.DRAFT_INVALID_ORIGINAL_POST);
		verify(original).isAuthor(USER_ID);
		verify(drafts, never()).saveAndFlush(any());
	}

	@DisplayName("동시 요청으로 유일 제약조건이 충돌하면 먼저 저장된 초안을 반환한다")
	@ParameterizedTest(name = "[{index}] 제약조건 이름이 {0}인 경우")
	@ValueSource(strings = {"uk_drafts_user_request", "drafts.uk_drafts_user_request"})
	void returnsWinningDraftAfterConcurrentInsert(String constraint) {
		Draft winner = savedDraft();
		when(drafts.findByUserIdAndRequestId(USER_ID, requestId))
			.thenReturn(Optional.empty()).thenReturn(Optional.of(winner));
		when(users.findById(USER_ID)).thenReturn(Optional.of(user));
		when(drafts.saveAndFlush(any(Draft.class))).thenThrow(duplicateKey(constraint));

		assertThat(service.create(USER_ID, newRequest(null))).isEqualTo(saved);

		verify(drafts, times(2)).findByUserIdAndRequestId(USER_ID, requestId);
		verify(drafts).saveAndFlush(any());
	}

	@Test
	@DisplayName("중복 요청 충돌 후 기존 초안이 사라졌으면 원래 예외를 다시 던진다")
	void rethrowsOriginalFailureIfWinningDraftIsGone() {
		var failure = duplicateKey(Draft.USER_REQUEST_CONSTRAINT);
		assertThatThrownBy(() -> transactions.recoverDuplicateRequest(USER_ID, requestId, failure))
			.isSameAs(failure);
		verify(drafts).findByUserIdAndRequestId(USER_ID, requestId);
	}

	@Test
	@DisplayName("다른 제약조건 위반은 초안을 재조회하지 않고 원래 예외를 다시 던진다")
	void doesNotRecoverOtherConstraints() {
		var failure = duplicateKey("uk_drafts_user_request_other");
		assertThatThrownBy(() -> transactions.recoverDuplicateRequest(USER_ID, requestId, failure))
			.isSameAs(failure);
		verifyNoInteractions(drafts);
	}

	private DraftRequest.Create newRequest(Long categoryId) {
		return new DraftRequest.Create(requestId, null, null, categoryId, "제목", "본문");
	}

	private DraftRequest.Create editRequest() {
		return new DraftRequest.Create(requestId, POST_ID, LocalDateTime.of(2026, 12, 17, 9, 40),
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
