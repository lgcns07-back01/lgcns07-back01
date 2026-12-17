package com.inspirecamp7.techblog.domain.draft.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.post.dto.PostRequest;
import com.inspirecamp7.techblog.domain.post.dto.PostResponse;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.domain.post.service.PostService;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.global.exception.BusinessException;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

@ExtendWith(MockitoExtension.class)
@DisplayName("저장한 초안의 발행 조건")
class DraftPublishHelperTest {

	private static final Long USER_ID = 7L;
	private static final Long POST_ID = 15L;
	private static final LocalDateTime BASE_TIME = LocalDateTime.parse("2026-12-17T09:40:00.123456");
	private static final PostRequest REQUEST = new PostRequest(3L, "제목", "본문");
	private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();

	@Mock PostRepository posts;
	@Mock PostService postService;
	@Mock User author;
	private DraftPublishHelper publisher;

	@BeforeEach
	void setUp() {
		publisher = new DraftPublishHelper(posts, postService, FACTORY.getValidator());
	}

	@AfterAll
	static void closeValidator() {
		FACTORY.close();
	}

	@Test
	@DisplayName("새 글은 저장된 값으로 등록하고 새 게시글 번호를 반환한다")
	void createsNewPost() {
		Draft draft = Draft.createNew(author, category(), "제목", "본문", UUID.randomUUID());
		when(postService.create(USER_ID, REQUEST)).thenReturn(new PostResponse.Id(91L));

		assertThat(publisher.publish(draft, USER_ID)).isEqualTo(91L);
		verifyNoInteractions(posts);
	}

	@ParameterizedTest(name = "[{index}] 카테고리={0}, 제목={1}, 본문={2}")
	@CsvSource({"false,제목,본문", "true,' ',본문", "true,제목,''"})
	@DisplayName("게시글 필수값이 누락된 초안은 발행할 수 없다")
	void rejectsIncompleteDraft(boolean hasCategory, String title, String content) {
		Draft draft = Draft.createNew(author, hasCategory ? category() : null, title, content, UUID.randomUUID());
		assertRejected(draft, DraftErrorCode.DRAFT_PUBLISH_INVALID);
	}

	@Test
	@DisplayName("잠근 원문과 기준 시각이 같으면 원래 글 번호로 수정한다")
	void appliesEditToSamePost() {
		givenOwnedOriginal(BASE_TIME);
		when(postService.update(POST_ID, USER_ID, REQUEST)).thenReturn(new PostResponse.Id(POST_ID));

		assertThat(publisher.publish(editDraft(), USER_ID)).isEqualTo(POST_ID);
	}

	@Test
	@DisplayName("원문 수정 시각의 1마이크로초 차이도 충돌로 처리한다")
	void rejectsChangedOriginal() {
		givenOwnedOriginal(BASE_TIME.plusNanos(1_000));
		assertRejected(editDraft(), DraftErrorCode.DRAFT_ORIGINAL_POST_CHANGED);
	}

	@Test
	@DisplayName("잠근 원문이 타인의 글이면 수정을 거부한다")
	void rejectsForeignOriginal() {
		givenLockedOriginal();
		assertRejected(editDraft(), DraftErrorCode.DRAFT_INVALID_ORIGINAL_POST);
	}

	@Test
	@DisplayName("원문을 잠글 때 글이 사라졌으면 수정을 거부한다")
	void rejectsMissingOriginal() {
		assertRejected(editDraft(), DraftErrorCode.DRAFT_ORIGINAL_POST_DELETED);
	}

	@Test
	@DisplayName("원문 연결이 사라진 수정안을 새 글로 발행하지 않는다")
	void rejectsUnlinkedEdit() {
		Draft draft = editDraft();
		ReflectionTestUtils.setField(draft, "originalPost", null);
		assertRejected(draft, DraftErrorCode.DRAFT_ORIGINAL_POST_DELETED);
		verifyNoInteractions(posts);
	}

	private Category category() {
		Category category = new Category("Java");
		ReflectionTestUtils.setField(category, "id", REQUEST.categoryId());
		return category;
	}

	private Draft editDraft() {
		Post original = new Post(author, category(), "원제", "원문");
		ReflectionTestUtils.setField(original, "id", POST_ID);
		return Draft.createEdit(author, original, BASE_TIME, category(), "제목", "본문", UUID.randomUUID());
	}

	private Post givenLockedOriginal() {
		Post post = mock(Post.class);
		when(posts.findForUpdateById(POST_ID)).thenReturn(Optional.of(post));
		return post;
	}

	private void givenOwnedOriginal(LocalDateTime updatedAt) {
		Post post = givenLockedOriginal();
		when(post.isAuthor(USER_ID)).thenReturn(true);
		when(post.getUpdatedAt()).thenReturn(updatedAt);
	}

	private void assertRejected(Draft draft, DraftErrorCode code) {
		assertThatThrownBy(() -> publisher.publish(draft, USER_ID))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(code);
		verifyNoInteractions(postService);
	}
}
