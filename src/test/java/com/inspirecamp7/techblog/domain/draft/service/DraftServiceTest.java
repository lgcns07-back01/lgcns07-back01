package com.inspirecamp7.techblog.domain.draft.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;
import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.draft.repository.DraftRepository;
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
	@Mock CategoryRepository categories;
	@Mock DraftCreationHelper creation;
	private DraftService service;

	@BeforeEach
	void setUp() {
		service = new DraftService(drafts, creation, new DraftHelper(categories, drafts));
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
