package com.inspirecamp7.techblog.domain.draft.service;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.stubbing.Answer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;
import com.inspirecamp7.techblog.domain.comment.entity.Comment;
import com.inspirecamp7.techblog.domain.comment.repository.CommentRepository;
import com.inspirecamp7.techblog.domain.draft.dto.DraftRequest;
import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse;
import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.entity.DraftKind;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.draft.repository.DraftEditPreviewRepository;
import com.inspirecamp7.techblog.domain.draft.repository.DraftRepository;
import com.inspirecamp7.techblog.domain.post.dto.PostRequest;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.domain.post.service.PostService;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.config.JpaConfig;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.exception.ErrorCode;

import jakarta.persistence.EntityManager;
import jakarta.validation.ConstraintViolationException;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(ValidationAutoConfiguration.class)
@Import({JpaConfig.class, PostService.class, DraftService.class, DraftPreviewService.class,
	DraftCreationHelper.class, DraftCreationTransactions.class, DraftFactory.class, DraftHelper.class, DraftPreviewHelper.class,
	DraftPublishHelper.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@DisplayName("MariaDB에서 AI 호출 없이 초안 저장과 발행 트랜잭션 검증")
class DraftIntegrationTest {

	@TestConfiguration(proxyBeanMethods = false)
	static class TimeConfig {
		@Bean
		Clock clock() {
			return Clock.systemUTC();
		}
	}

	@Autowired DraftService service;
	@Autowired DraftPreviewService previews;
	@Autowired DraftEditPreviewRepository records;
	@Autowired PostService postService;
	@Autowired PostRepository posts;
	@Autowired UserRepository users;
	@Autowired CategoryRepository categories;
	@Autowired CommentRepository comments;
	@Autowired JdbcTemplate jdbc;
	@Autowired EntityManager entityManager;
	@MockitoSpyBean DraftRepository drafts;
	@MockitoSpyBean DraftHelper helper;

	private User author;
	private User other;
	private Long categoryId;

	@BeforeEach
	void createFixtures() {
		author = createUser();
		other = createUser();
		categoryId = categories.save(new Category("draft-" + UUID.randomUUID())).getId();
	}

	@AfterEach
	void cleanUp() {
		// 각 서비스 호출이 실제 커밋하므로 이번 테스트에서 만든 사용자 데이터만 정리한다.
		for (User user : List.of(author, other)) {
			for (String table : List.of("draft_edit_previews", "drafts", "comments", "posts")) {
				jdbc.update("delete from " + table + " where user_id = ?", user.getId());
			}
			users.deleteById(user.getId());
		}
		categories.deleteById(categoryId);
	}

	@Test
	@DisplayName("서비스 직접 호출에서도 원문 ID와 기준 시각이 한쪽만 있으면 저장하지 않는다")
	void validatesInternalCalls() {
		var request = new DraftRequest.Create(UUID.randomUUID(), 15L, null, null, "제목", null);
		assertThatThrownBy(() -> save(request)).isInstanceOf(ConstraintViolationException.class);
		assertThat(ownDrafts()).isEmpty();
	}

	@ParameterizedTest(name = "[{index}] 수정안={0}")
	@ValueSource(booleans = {false, true})
	@DisplayName("최초 저장을 그대로 재시도하면 같은 초안 ID와 버전을 반환하고 내용은 바뀌지 않는다")
	void retriesUnchangedDraft(boolean edit) {
		var request = firstRequest(edit);
		var first = save(request);
		var before = detail(first);

		var retry = save(request);

		assertThat(retry.draftId()).isEqualTo(first.draftId());
		assertThat(retry.kind()).isEqualTo(first.kind());
		assertThat(retry.version()).isEqualTo(first.version());
		assertThat(detail(retry)).isEqualTo(before);
		assertThat(ownDrafts()).hasSize(1);
	}

	@ParameterizedTest(name = "[{index}] 수정안={0}")
	@ValueSource(booleans = {false, true})
	@DisplayName("다른 세션이 변경한 버전은 최초 저장 재시도 응답으로 발행할 수 없다")
	void retryCannotPublishAnotherSessionsEdit(boolean edit) {
		var request = firstRequest(edit);
		var first = save(request);
		// 테스트 트랜잭션이 없으므로 update는 별도 영속성 컨텍스트에서 커밋된다.
		var updated = service.update(first.draftId(), author.getId(), updateRequest(first));
		var changed = detail(updated);
		assertThat(changed.version()).isGreaterThan(first.version());
		assertThat(changed.content()).isEqualTo("다시 저장");

		assertFailure(() -> save(request), DraftErrorCode.DRAFT_VERSION_CONFLICT);
		assertThat(DraftErrorCode.DRAFT_VERSION_CONFLICT.getStatus()).isEqualTo(HttpStatus.CONFLICT);
		assertFailure(() -> publish(first), DraftErrorCode.DRAFT_VERSION_CONFLICT);
		assertThat(ownDrafts()).extracting(DraftResponse.Summary::version).containsExactly(updated.version());
		assertThat(detail(updated)).isEqualTo(changed);
		assertThat(jdbc.queryForList("select content from posts where user_id = ?", String.class, author.getId()))
			.as("재시도 전 공개 본문").isEqualTo(edit ? List.of("원문") : List.of());
	}

	@ParameterizedTest(name = "[{index}] 발행 여부={0}")
	@ValueSource(booleans = {false, true})
	@DisplayName("삭제·발행한 NEW의 최초 저장 요청을 다시 보내면 별도 초안이 생긴다")
	void replayingRemovedNewCreatesAnotherDraft(boolean published) {
		var request = newRequest(categoryId);
		var first = save(request);
		if (published) {
			publish(first);
		} else {
			delete(first);
		}

		var replay = save(request);

		assertThat(replay.draftId()).isNotEqualTo(first.draftId());
		assertThat(replay.kind()).isEqualTo(DraftKind.NEW);
		assertThat(replay.version()).isZero();
		assertThat(ownDrafts()).extracting(DraftResponse.Summary::draftId).containsExactly(replay.draftId());
		assertThat(postCount()).isEqualTo(published ? 1 : 0);
	}

	@ParameterizedTest(name = "[{index}] 발행 여부={0}")
	@ValueSource(booleans = {false, true})
	@DisplayName("삭제·발행한 EDIT의 최초 저장 요청은 이미 소비한 미리보기로 재생성할 수 없다")
	void replayingRemovedEditRejectsConsumedPreview(boolean published) {
		var original = createPost();
		var request = editRequest(openEdit(original));
		var first = save(request);
		if (published) {
			publish(first);
		} else {
			delete(first);
		}

		assertFailure(() -> save(request), DraftErrorCode.DRAFT_EDIT_UNAVAILABLE);
		assertThat(ownDrafts()).isEmpty();
		assertThat(records.existsById(request.requestId())).isFalse();
		assertThat(reload(original).getContent()).isEqualTo(published ? request.content() : original.getContent());
	}

	@Test
	@DisplayName("원문을 삭제해도 버전 0인 수정안은 재조회할 수 있고 초안까지 삭제하면 원문 없음으로 거부한다")
	void retryAfterOriginalDeletionDependsOnRemainingDraft() {
		var request = firstRequest(true);
		var saved = save(request);
		postService.delete(request.originalPostId(), author.getId());

		assertThat(save(request).draftId()).isEqualTo(saved.draftId());
		assertThat(detail(saved).originalPostId()).isNull();
		delete(saved);

		assertFailure(() -> save(request), PostErrorCode.NOT_FOUND);
		assertThat(ownDrafts()).isEmpty();
	}

	@Test
	@DisplayName("같은 UUID를 사용해도 사용자별로 초안을 분리하고 타인의 접근은 모두 차단한다")
	void scopesAllOperationsToAuthor() {
		var request = newRequest(null);
		var mine = save(request);
		Long userId = other.getId();
		var theirs = service.create(userId, request);
		assertThat(ownDrafts()).extracting(DraftResponse.Summary::draftId).containsExactly(mine.draftId());
		assertThat(theirs.draftId()).isNotEqualTo(mine.draftId());

		Long id = mine.draftId();
		assertHidden(() -> service.getDraft(id, userId));
		assertHidden(() -> service.update(id, userId, updateRequest(mine)));
		assertHidden(() -> service.delete(id, userId, mine.version()));
		assertHidden(() -> service.publish(id, userId, new DraftRequest.Publish(mine.version())));
	}

	@Test
	@DisplayName("같은 수정 시각의 초안은 ID 역순으로 조회하고 재저장한 버전으로만 삭제한다")
	void ordersAndVersionsDrafts() {
		var first = save(newRequest(null));
		var second = save(newRequest(null));
		jdbc.update("update drafts set updated_at = '2026-12-17 10:00:00' where user_id = ?", author.getId());
		assertThat(ownDrafts()).extracting(DraftResponse.Summary::draftId)
			.containsExactly(second.draftId(), first.draftId());

		var updated = service.update(first.draftId(), author.getId(), updateRequest(first));
		assertThat(updated.version()).isEqualTo(first.version() + 1);
		assertFailure(() -> delete(first), DraftErrorCode.DRAFT_VERSION_CONFLICT);
		delete(updated);
		assertThat(ownDrafts()).extracting(DraftResponse.Summary::draftId).containsExactly(second.draftId());
	}

	@Test
	@DisplayName("수정안 저장은 미리보기 한 건만 소비하고 발행은 원문 ID와 댓글을 유지한다")
	void appliesVerifiedEdit() {
		Post original = createPost();
		var comment = comments.save(Comment.builder().post(original).user(author).content("댓글").build());
		var preview = openEdit(original);
		var second = openEdit(original);
		assertThat(preview.requestId()).isNotNull().isNotEqualTo(second.requestId());
		var request = editRequest(preview);
		var saved = save(request);

		assertThat(records.existsById(preview.requestId())).isFalse();
		assertThat(records.existsById(second.requestId())).isTrue();
		assertThat(save(request).draftId()).isEqualTo(saved.draftId());
		assertThat(reload(original).getTitle()).isEqualTo("원제");
		assertThat(publish(saved)).isEqualTo(original.getId());
		assertThat(reload(original).getTitle()).isEqualTo("수정 제목");
		assertThat(reload(original).getCreatedAt()).isEqualTo(original.getCreatedAt());
		assertThat(comments.existsById(comment.getId())).isTrue();
		assertThat(ownDrafts()).isEmpty();
	}

	@Test
	@DisplayName("기록 연장은 DB의 만료만 변경하고 다른 탭이 수정하기 전의 원문 기준을 유지한다")
	void renewsWithoutRebasingOnNewContent() {
		var original = createPost();
		var preview = openEdit(original);
		var id = preview.requestId();
		var earlierExpiry = LocalDateTime.now(ZoneOffset.UTC).plusMinutes(2);
		jdbc.update("update draft_edit_previews set expires_at = ? where request_id = ?",
			earlierExpiry, id.toString());
		postService.update(original.getId(), author.getId(),
			new PostRequest(categoryId, "다른 탭", "최신 본문", preview.postVersion()));

		assertFailure(() -> previews.renewEdit(other.getId(), id), DraftErrorCode.DRAFT_EDIT_UNAVAILABLE);
		var renewed = previews.renewEdit(author.getId(), id);
		var record = records.findById(id).orElseThrow();
		assertThat(record.getExpiresAt()).isAfter(earlierExpiry);
		assertThat(record.getExpiresAt().toInstant(ZoneOffset.UTC)).isEqualTo(renewed.expiresAt());
		assertThat(record.getBasePostVersion()).isEqualTo(preview.postVersion());
		assertThat(record.getBasePostUpdatedAt()).isEqualTo(preview.basePostUpdatedAt());

		var saved = save(editRequest(preview));
		assertFailure(() -> previews.renewEdit(author.getId(), id), DraftErrorCode.DRAFT_EDIT_UNAVAILABLE);
		assertFailure(() -> publish(saved), DraftErrorCode.DRAFT_ORIGINAL_POST_CHANGED);
		assertThat(detail(saved).content()).isEqualTo("수정 본문");
		assertThat(reload(original).getContent()).isEqualTo("최신 본문");
	}

	@Test
	@DisplayName("장시간 비활성으로 만료된 원문 기록은 연장하거나 최초 저장에 사용할 수 없다")
	void doesNotRestoreExpiredPreview() {
		var preview = openEdit(createPost());
		jdbc.update("update draft_edit_previews set expires_at = ? where request_id = ?",
			LocalDateTime.now(ZoneOffset.UTC).minusHours(1), preview.requestId().toString());

		assertFailure(() -> previews.renewEdit(author.getId(), preview.requestId()),
			DraftErrorCode.DRAFT_EDIT_UNAVAILABLE);
		assertFailure(() -> save(editRequest(preview)), DraftErrorCode.DRAFT_EDIT_UNAVAILABLE);
		assertThat(ownDrafts()).isEmpty();
	}

	@Test
	@DisplayName("원문을 읽은 뒤 저장 전에 변경됐으면 예전 시각을 유지하고 발행을 거부한다")
	void preservesReadTimeThroughSaveAndUpdate() {
		Post original = createPost();
		var preview = openEdit(original);
		jdbc.update("update posts set title = '다른 탭', updated_at = updated_at + interval 1 second where id = ?",
			original.getId());

		var saved = save(editRequest(preview));
		var updated = service.update(saved.draftId(), author.getId(), updateRequest(saved));

		assertFailure(() -> publish(updated), DraftErrorCode.DRAFT_ORIGINAL_POST_CHANGED);
		assertThat(detail(updated).basePostUpdatedAt()).isEqualTo(preview.basePostUpdatedAt());
		assertThat(reload(original).getTitle()).isEqualTo("다른 탭");
	}

	@Test
	@DisplayName("원문 수정 시각이 같아도 미리보기 이후 원문 버전이 바뀌면 발행할 수 없다")
	void preservesPreviewVersionWhenTimestampMatches() {
		Post original = createPost();
		var preview = openEdit(original);
		postService.update(original.getId(), author.getId(),
			new PostRequest(categoryId, "다른 탭", "최신 본문", original.getVersion()));
		jdbc.update("update posts set updated_at = ? where id = ?", preview.basePostUpdatedAt(), original.getId());
		assertThat(reload(original).getVersion()).isEqualTo(original.getVersion() + 1);
		assertThat(reload(original).getUpdatedAt()).isEqualTo(preview.basePostUpdatedAt());

		var saved = save(editRequest(preview));
		assertFailure(() -> publish(saved), DraftErrorCode.DRAFT_ORIGINAL_POST_CHANGED);
		assertThat(detail(saved).content()).isEqualTo("수정 본문");
		assertThat(reload(original).getContent()).isEqualTo("최신 본문");
	}

	@Test
	@DisplayName("MariaDB에 실제 생성된 두 초안 외래 키의 삭제 규칙은 SET NULL이다")
	void verifiesDraftForeignKeys() {
		assertThat(jdbc.queryForObject("select version()", String.class)).containsIgnoringCase("MariaDB");
		var rules = jdbc.queryForList("""
			select concat(k.column_name, ' -> ', k.referenced_table_name, '.', k.referenced_column_name, ' ', r.delete_rule)
			from information_schema.key_column_usage k
			join information_schema.referential_constraints r
			  on r.constraint_schema = k.constraint_schema and r.table_name = k.table_name
			  and r.constraint_name = k.constraint_name
			where k.table_schema = database() and k.table_name = 'drafts'
			  and k.column_name in ('category_id', 'original_post_id')
			""", String.class);
		assertThat(rules).containsExactlyInAnyOrder(
			"category_id -> categories.id SET NULL", "original_post_id -> posts.id SET NULL");
	}

	@Test
	@DisplayName("원문과 카테고리를 삭제해도 수정안은 남고 새 글로 자동 발행되지 않는다")
	void preservesDraftWhenReferencesDisappear() {
		Post original = createPost();
		var saved = save(editRequest(openEdit(original)));
		var before = detail(saved);
		assertThat(before.originalPostId()).isEqualTo(original.getId());
		assertThat(before.categoryId()).isEqualTo(categoryId);

		postService.delete(original.getId(), author.getId());
		var afterPostDelete = detail(saved);
		assertThat(afterPostDelete.originalPostId()).isNull();
		assertThat(afterPostDelete.categoryId()).isEqualTo(categoryId);
		categories.deleteById(categoryId);

		var draft = detail(saved);
		assertThat(draft.kind()).isEqualTo(DraftKind.EDIT);
		assertThat(draft.originalPostId()).isNull();
		assertThat(draft.categoryId()).isNull();
		assertThat(draft.content()).isEqualTo("수정 본문");
		assertFailure(() -> publish(saved), DraftErrorCode.DRAFT_ORIGINAL_POST_DELETED);
	}

	@Test
	@DisplayName("초안 저장이 실패하면 미리보기 삭제도 롤백되어 같은 요청을 재시도할 수 있다")
	void rollsBackPreviewConsumption() {
		var preview = openEdit(createPost());
		var request = editRequest(preview);
		doAnswer(failAfterFlush()).when(drafts).saveAndFlush(any(Draft.class));

		assertRollback(() -> save(request));
		assertThat(records.existsById(preview.requestId())).isTrue();
		reset(drafts);
		assertThat(save(request).kind()).isEqualTo(DraftKind.EDIT);
	}

	@ParameterizedTest(name = "[{index}] 원문 수정 여부={0}")
	@ValueSource(booleans = {false, true})
	@DisplayName("초안 삭제 단계에서 실패하면 공개 글 등록과 수정은 롤백되고 초안은 남는다")
	void rollsBackPublication(boolean edit) {
		Post original = createPost();
		var saved = save(edit ? editRequest(openEdit(original)) : newRequest(categoryId));
		doAnswer(failAfterFlush()).when(drafts).delete(any(Draft.class));

		assertRollback(() -> publish(saved));
		assertThat(detail(saved).version()).isEqualTo(saved.version());
		assertThat(reload(original).getTitle()).isEqualTo("원제");
		assertThat(postCount()).isOne();
	}

	@Test
	@DisplayName("연장과 최초 저장이 동시에 요청돼도 기록을 한 번 소비하고 다시 만들지 않는다")
	void serializesRenewalAndFirstSave() throws Exception {
		var preview = openEdit(createPost());
		var request = editRequest(preview);
		var start = new CyclicBarrier(2);
		var executor = Executors.newSingleThreadExecutor();
		try {
			var renewal = executor.submit(() -> {
				start.await(10, SECONDS);
				try {
					return previews.renewEdit(author.getId(), preview.requestId()).requestId();
				} catch (BusinessException failure) {
					// 최초 저장이 먼저 커밋되면 연장할 기록이 없다.
					assertThat(failure.getErrorCode()).isEqualTo(DraftErrorCode.DRAFT_EDIT_UNAVAILABLE);
					return null;
				}
			});
			start.await(10, SECONDS);
			var saved = save(request);
			var renewedId = renewal.get(20, SECONDS);
			if (renewedId != null) {
				assertThat(renewedId).isEqualTo(preview.requestId());
			}
			assertThat(records.existsById(preview.requestId())).isFalse();
			assertThat(save(request).draftId()).isEqualTo(saved.draftId());
			assertThat(ownDrafts()).hasSize(1);
		} finally {
			executor.shutdownNow();
			executor.awaitTermination(10, SECONDS);
		}
	}

	@Test
	@DisplayName("같은 미리보기를 동시에 저장해도 한 번만 소비하고 동일한 초안 ID를 반환한다")
	void savesConcurrentEditsOnce() throws Exception {
		var request = editRequest(openEdit(createPost()));
		assertSingleDraftAfterConcurrentSave(request);
		assertThat(records.existsById(request.requestId())).isFalse();
	}

	@Test
	@DisplayName("두 요청이 모두 최초 조회를 통과하면 실제 유일 제약 충돌 후 같은 초안을 반환한다")
	void recoversConcurrentInsert() throws Exception {
		var request = newRequest(null);
		CyclicBarrier bothRead = new CyclicBarrier(2);
		doAnswer(call -> {
			bothRead.await(10, SECONDS);
			return null;
		}).when(helper).findOptionalCategory(null);

		assertSingleDraftAfterConcurrentSave(request);
	}

	@ParameterizedTest(name = "[{index}] 수정안={0}")
	@ValueSource(booleans = {false, true})
	@DisplayName("같은 초안을 동시에 발행하면 한 번만 반영되고 후속 요청은 초안을 찾을 수 없다")
	void publishesOnce(boolean edit) throws Exception {
		var request = firstRequest(edit);
		var saved = save(request);
		var bothRead = new CyclicBarrier(2);
		doAnswer(call -> {
			var target = call.callRealMethod();
			bothRead.await(10, SECONDS);
			return target;
		}).when(helper).findPublishTarget(saved.draftId(), author.getId(), saved.version());

		var results = concurrently(() -> {
			try {
				return publish(saved);
			} catch (BusinessException failure) {
				assertThat(failure.getErrorCode()).isEqualTo(DraftErrorCode.DRAFT_NOT_FOUND);
				return -1L;
			}
		});

		Long postId = ownPostId();
		assertThat(results).containsExactlyInAnyOrder(-1L, postId);
		if (edit) {
			assertThat(postId).isEqualTo(request.originalPostId());
		}
		var post = posts.findById(postId).orElseThrow();
		assertThat(post.getContent()).isEqualTo(request.content());
		assertThat(post.getVersion()).isEqualTo(edit ? 1L : 0L);
		assertThat(ownDrafts()).isEmpty();
	}

	private Answer<Void> failAfterFlush() {
		return call -> {
			entityManager.flush();
			throw new IllegalStateException("롤백 검증");
		};
	}

	private void assertRollback(ThrowingCallable action) {
		assertThatThrownBy(action).isInstanceOf(IllegalStateException.class).hasMessage("롤백 검증");
	}

	private void assertSingleDraftAfterConcurrentSave(DraftRequest.Create request) throws Exception {
		var ids = concurrently(() -> save(request).draftId());
		assertThat(ids.get(0)).isEqualTo(ids.get(1));
		assertThat(ownDrafts()).hasSize(1);
	}

	private List<Long> concurrently(Callable<Long> action) throws Exception {
		var executor = Executors.newFixedThreadPool(2);
		try {
			var start = new CyclicBarrier(2);
			Callable<Long> task = () -> {
				start.await(10, SECONDS);
				return action.call();
			};
			var first = executor.submit(task);
			var second = executor.submit(task);
			return List.of(first.get(20, SECONDS), second.get(20, SECONDS));
		} finally {
			executor.shutdownNow();
			executor.awaitTermination(10, SECONDS);
		}
	}

	private User createUser() {
		String name = UUID.randomUUID().toString();
		return users.save(User.builder().email(name + "@example.com").nickname(name).password("unused").build());
	}

	private Post createPost() {
		Long id = postService.create(author.getId(), new PostRequest(categoryId, "원제", "원문")).id();
		return posts.findById(id).orElseThrow();
	}

	private Post reload(Post post) {
		return posts.findById(post.getId()).orElseThrow();
	}

	private int postCount() {
		return jdbc.queryForObject("select count(*) from posts where user_id = ?", Integer.class, author.getId());
	}

	private Long ownPostId() {
		return jdbc.queryForObject("select id from posts where user_id = ?", Long.class, author.getId());
	}

	private DraftResponse.EditPreview openEdit(Post post) {
		return previews.openEdit(author.getId(), post.getId());
	}

	private DraftRequest.Create editRequest(DraftResponse.EditPreview preview) {
		return new DraftRequest.Create(preview.requestId(), preview.originalPostId(), preview.basePostUpdatedAt(),
			categoryId, "수정 제목", "수정 본문");
	}

	private DraftRequest.Create newRequest(Long category) {
		return new DraftRequest.Create(UUID.randomUUID(), null, null, category, "제목", "본문");
	}

	private DraftRequest.Create firstRequest(boolean edit) {
		return edit ? editRequest(openEdit(createPost())) : newRequest(categoryId);
	}

	private DraftRequest.Update updateRequest(DraftResponse.Saved saved) {
		return new DraftRequest.Update(categoryId, "변경", "다시 저장", saved.version());
	}

	private DraftResponse.Saved save(DraftRequest.Create request) {
		return service.create(author.getId(), request);
	}

	private DraftResponse.Detail detail(DraftResponse.Saved saved) {
		return service.getDraft(saved.draftId(), author.getId());
	}

	private List<DraftResponse.Summary> ownDrafts() {
		return service.getDrafts(author.getId(), 0, 10).content();
	}

	private void delete(DraftResponse.Saved saved) {
		service.delete(saved.draftId(), author.getId(), saved.version());
	}

	private Long publish(DraftResponse.Saved saved) {
		return service.publish(saved.draftId(), author.getId(), new DraftRequest.Publish(saved.version())).postId();
	}

	private void assertHidden(ThrowingCallable action) {
		assertFailure(action, DraftErrorCode.DRAFT_NOT_FOUND);
	}

	private void assertFailure(ThrowingCallable action, ErrorCode code) {
		assertThatThrownBy(action).isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(code);
	}
}
