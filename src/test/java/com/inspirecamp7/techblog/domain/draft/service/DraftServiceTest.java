package com.inspirecamp7.techblog.domain.draft.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.PostCategoryRepository;
import com.inspirecamp7.techblog.domain.draft.dto.DraftRequest;
import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.draft.repository.DraftRepository;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.exception.CommonErrorCode;
import com.inspirecamp7.techblog.global.exception.ErrorCode;

@ExtendWith(MockitoExtension.class)
@DisplayName("본인 초안 관리")
class DraftServiceTest {

	private static final Long USER_ID = 7L;
	private static final Long DRAFT_ID = 42L;

	@Mock DraftRepository drafts;
	@Mock DraftRepository.PublishTarget target;
	@Mock PostCategoryRepository categories;
	@Mock PostRepository posts;
	@Mock DraftCreationHelper creation;
	@Mock DraftPublishHelper publisher;
	private DraftService service;

	@BeforeEach
	void setUp() {
		service = new DraftService(drafts, creation, new DraftHelper(categories, drafts, posts), publisher);
	}

	@Test
	@DisplayName("목록은 본인 초안의 페이징 정보를 유지하고 빈 제목에만 대체 문구를 표시한다")
	void listsOwnedSummaries() {
		var request = PageRequest.of(1, 2);
		var rows = List.of(summary("제목"), summary("  "));
		when(drafts.findSummariesByUserId(USER_ID, request)).thenReturn(new PageImpl<>(rows, request, 5));

		var page = service.getDrafts(USER_ID, 1, 2);

		assertThat(page.content()).extracting("title").containsExactly("제목", "제목 없음");
		assertThat(page.page()).isEqualTo(1);
		assertThat(page.size()).isEqualTo(2);
		assertThat(page.totalElements()).isEqualTo(5);
		assertThat(page.totalPages()).isEqualTo(3);
		assertThat(page.first()).isFalse();
		assertThat(page.last()).isFalse();
	}

	@ParameterizedTest(name = "[{index}] page={0}, size={1}")
	@CsvSource({"-1,10", "0,0", "0,101", "2147483647,2"})
	@DisplayName("페이지 번호, 크기 또는 조회 시작 위치가 범위를 벗어나면 조회하지 않는다")
	void rejectsBadPage(int page, int size) {
		assertFailure(() -> service.getDrafts(USER_ID, page, size), CommonErrorCode.INVALID_REQUEST);
		verifyNoInteractions(drafts);
	}

	@Test
	@DisplayName("상세 조회에서는 빈 제목을 그대로 유지하고 본문을 반환한다")
	void returnsEditableDetails() {
		givenDraft(Draft.createNew(mock(User.class), null, null, "본문", UUID.randomUUID()));

		var detail = service.getDraft(DRAFT_ID, USER_ID);

		assertThat(detail.title()).isEmpty();
		assertThat(detail.content()).isEqualTo("본문");
		assertThat(detail.categoryId()).isNull();
	}

	@Test
	@DisplayName("본인 소유의 초안이 없으면 존재 여부를 구분하지 않는다")
	void hidesMissingOrForeignDrafts() {
		assertFailure(() -> service.getDraft(DRAFT_ID, USER_ID), DraftErrorCode.DRAFT_NOT_FOUND);
	}

	@Test
	@DisplayName("재저장하면 편집 필드만 변경하고 원문 연결과 기준 시각은 유지한다")
	void updatesOnlyEditableFields() {
		Draft draft = givenEditDraft();
		Post original = draft.getOriginalPost();
		LocalDateTime baseTime = draft.getBasePostUpdatedAt();
		Category category = new Category("Java");
		when(categories.findById(3L)).thenReturn(Optional.of(category));

		var saved = service.update(DRAFT_ID, USER_ID, updateRequest(0L));

		assertThat(saved.draftId()).isEqualTo(DRAFT_ID);
		assertThat(draft.isEdit()).isTrue();
		assertThat(draft.getOriginalPost()).isSameAs(original);
		assertThat(draft.getBasePostUpdatedAt()).isEqualTo(baseTime);
		assertThat(draft.getBasePostVersion()).isEqualTo(3L);
		assertThat(draft.getCategory()).isSameAs(category);
		assertThat(draft.getTitle()).isEqualTo("변경");
		assertThat(draft.getContent()).isEmpty();
		verify(drafts).flush();
	}

	@Test
	@DisplayName("재저장하려는 카테고리가 없으면 기존 내용을 유지한다")
	void rejectsMissingCategory() {
		Draft draft = givenEditDraft();
		assertFailure(() -> service.update(DRAFT_ID, USER_ID, updateRequest(0L)), PostErrorCode.CATEGORY_NOT_FOUND);
		assertThat(draft.getTitle()).isEqualTo("원제");
		verify(drafts, never()).flush();
	}

	@Test
	@DisplayName("삭제는 요청한 초안 한 건에만 적용한다")
	void deletesOwnedDraft() {
		Draft draft = givenEditDraft();
		service.delete(DRAFT_ID, USER_ID, 0L);
		verify(drafts).delete(draft);
		verify(drafts).flush();
	}

	@ParameterizedTest(name = "[{index}] {0}")
	@ValueSource(strings = {"수정", "삭제"})
	@DisplayName("읽었던 버전이 다르면 수정과 삭제를 모두 거부한다")
	void rejectsStaleVersion(String operation) {
		givenEditDraft();
		assertFailure(change(operation, 1L), DraftErrorCode.DRAFT_VERSION_CONFLICT);
		verifyNoInteractions(categories);
		verify(drafts, never()).delete(any());
		verify(drafts, never()).flush();
	}

	@ParameterizedTest(name = "[{index}] {0}")
	@ValueSource(strings = {"수정", "삭제"})
	@DisplayName("버전 확인 후 발생한 낙관적 잠금 충돌도 같은 오류로 처리한다")
	void translatesOptimisticConflict(String operation) {
		givenEditDraft();
		doThrow(new OptimisticLockingFailureException("동시 변경")).when(drafts).flush();
		assertFailure(change(operation, 0L), DraftErrorCode.DRAFT_VERSION_CONFLICT);
	}

	@Test
	@DisplayName("발행할 본인 초안을 잠근 뒤 게시글 저장이 성공하면 해당 초안만 삭제한다")
	void publishesLockedDraft() {
		givenPublishTarget(3L, 15L);
		Draft draft = givenLockedDraft(0L);
		when(categories.findById(3L)).thenReturn(Optional.of(new Category("Java")));
		when(posts.findForUpdateById(15L)).thenReturn(Optional.of(mock(Post.class)));
		when(publisher.publish(draft, USER_ID)).thenReturn(91L);

		assertThat(publish(0L)).isEqualTo(91L);

		var order = inOrder(drafts, categories, posts, publisher);
		order.verify(drafts).findPublishTarget(DRAFT_ID, USER_ID);
		order.verify(categories).findById(3L);
		order.verify(posts).findForUpdateById(15L);
		order.verify(drafts).findForUpdateByIdAndUserId(DRAFT_ID, USER_ID);
		order.verify(publisher).publish(draft, USER_ID);
		order.verify(drafts).delete(draft);
	}

	@Test
	@DisplayName("원문을 잠글 때 글이 사라졌으면 수정을 거부한다")
	void rejectsMissingOriginal() {
		givenPublishTarget(null, 15L);

		assertFailure(() -> publish(0L), DraftErrorCode.DRAFT_ORIGINAL_POST_DELETED);
		verify(posts).findForUpdateById(15L);
		verify(drafts, never()).findForUpdateByIdAndUserId(any(), any());
		verify(drafts, never()).delete(any());
		verifyNoInteractions(publisher);
	}

	@Test
	@DisplayName("이미 발행됐거나 다른 사람의 초안이면 발행하지 않는다")
	void rejectsMissingDraftOnPublish() {
		assertFailure(() -> publish(0L), DraftErrorCode.DRAFT_NOT_FOUND);
		verifyNoInteractions(publisher);
	}

	@Test
	@DisplayName("발행 잠금 획득 후 버전이 다르면 게시글을 저장하거나 초안을 삭제하지 않는다")
	void rejectsStalePublish() {
		givenPublishTarget(null, null);
		givenLockedDraft(1L);
		assertFailure(() -> publish(0L), DraftErrorCode.DRAFT_VERSION_CONFLICT);
		verify(drafts).findForUpdateByIdAndUserId(DRAFT_ID, USER_ID);
		verifyNoInteractions(categories, posts, publisher);
		verify(drafts, never()).delete(any());
	}

	private void givenPublishTarget(Long categoryId, Long postId) {
		when(target.getCategoryId()).thenReturn(categoryId);
		when(target.getOriginalPostId()).thenReturn(postId);
		when(target.getVersion()).thenReturn(0L);
		when(drafts.findPublishTarget(DRAFT_ID, USER_ID)).thenReturn(Optional.of(target));
	}

	private Draft givenLockedDraft(Long version) {
		Draft draft = mock(Draft.class);
		when(draft.getVersion()).thenReturn(version);
		when(drafts.findForUpdateByIdAndUserId(DRAFT_ID, USER_ID)).thenReturn(Optional.of(draft));
		return draft;
	}

	private Long publish(Long version) {
		return service.publish(DRAFT_ID, USER_ID, new DraftRequest.Publish(version)).postId();
	}

	private Draft givenEditDraft() {
		Draft draft = Draft.createEdit(mock(User.class), mock(Post.class), LocalDateTime.of(2026, 12, 17, 9, 40),
			3L, null, "원제", "본문", UUID.randomUUID());
		ReflectionTestUtils.setField(draft, "id", DRAFT_ID);
		ReflectionTestUtils.setField(draft, "version", 0L);
		givenDraft(draft);
		return draft;
	}

	private DraftRequest.Update updateRequest(Long version) {
		return new DraftRequest.Update(3L, "변경", null, version);
	}

	private ThrowingCallable change(String operation, Long version) {
		return operation.equals("수정")
			? () -> service.update(DRAFT_ID, USER_ID, new DraftRequest.Update(null, "변경", null, version))
			: () -> service.delete(DRAFT_ID, USER_ID, version);
	}

	private DraftRepository.SummaryRow summary(String title) {
		var row = mock(DraftRepository.SummaryRow.class);
		when(row.getTitle()).thenReturn(title);
		return row;
	}

	private void givenDraft(Draft draft) {
		when(drafts.findByIdAndUserId(DRAFT_ID, USER_ID)).thenReturn(Optional.of(draft));
	}

	private void assertFailure(ThrowingCallable action, ErrorCode code) {
		assertThatThrownBy(action).isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(code);
	}
}
