package com.inspirecamp7.techblog.domain.draft.service;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mockingDetails;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.invocation.InvocationOnMock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;
import com.inspirecamp7.techblog.domain.comment.entity.Comment;
import com.inspirecamp7.techblog.domain.comment.repository.CommentRepository;
import com.inspirecamp7.techblog.domain.draft.dto.DraftRequest;
import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.draft.repository.DraftRepository;
import com.inspirecamp7.techblog.domain.post.dto.PostRequest;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.domain.post.service.PostService;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.exception.ErrorCode;
import com.inspirecamp7.techblog.global.security.details.CustomUserDetails;

import jakarta.persistence.EntityManager;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("MariaDB에서 초안 발행과 게시글 수정 및 부모 행 삭제의 경합 검증")
class DraftConcurrencyTest {

	@Autowired MockMvc mvc;
	@Autowired ObjectMapper json;
	@Autowired DraftService service;
	@Autowired DraftPreviewService previews;
	@Autowired DraftRepository drafts;
	@Autowired CommentRepository comments;
	@Autowired UserRepository users;
	@Autowired JdbcTemplate jdbc;
	@Autowired EntityManager entityManager;
	@Autowired TransactionTemplate transaction;
	@MockitoSpyBean CategoryRepository categories;
	@MockitoSpyBean PostRepository posts;
	@MockitoSpyBean PostService postService;
	@MockitoSpyBean DraftHelper helper;

	private final ExecutorService workers = Executors.newFixedThreadPool(2);
	private final CountDownLatch paused = new CountDownLatch(1);
	private final CountDownLatch resume = new CountDownLatch(1);
	private final CompletableFuture<Long> deletingConnection = new CompletableFuture<>();
	private User author;
	private Long categoryId;

	@BeforeEach
	void createFixtures() {
		String name = UUID.randomUUID().toString();
		author = users.save(User.builder().email(name + "@example.com").nickname(name).password("unused").build());
		categoryId = categories.save(new Category("draft-" + name)).getId();
	}

	@AfterEach
	void cleanUp() throws InterruptedException {
		resume.countDown();
		workers.shutdownNow();
		assertThat(workers.awaitTermination(15, SECONDS)).isTrue();
		for (String table : List.of("draft_edit_previews", "drafts", "comments", "posts")) {
			jdbc.update("delete from " + table + " where user_id = ?", author.getId());
		}
		users.deleteById(author.getId());
		categories.deleteById(categoryId);
	}

	@Test
	@DisplayName("일반 수정이 원문을 읽은 뒤 수정안이 먼저 커밋되면 일반 수정은 409로 거부한다")
	void rejectsUpdateOvertakingPublishedEdit() throws Exception {
		Long postId = createPost();
		var saved = saveEdit(postId);
		var request = updateRequest(postId);
		// 서비스 본문은 실행했지만 트랜잭션 인터셉터가 아직 변경을 flush하거나 커밋하지 않은 시점이다.
		doAnswer(this::pauseAfterCall).when(postService).update(postId, author.getId(), request);
		var pending = workers.submit(() -> update(postId, request));
		assertThat(paused.await(10, SECONDS)).as("일반 수정의 원문 조회").isTrue();

		assertThat(publish(saved).getResponse().getStatus()).isEqualTo(200);
		assertPost(postId, "수정안", "발행 본문");
		assertThat(drafts.existsById(saved.draftId())).isFalse();
		resume.countDown();

		assertPostConflict(pending.get(15, SECONDS), postId, "수정안", "발행 본문");
	}

	@Test
	@DisplayName("일반 수정이 먼저 커밋되면 이전 원문에 대한 발행은 409로 거부하고 수정안을 보존한다")
	void keepsDraftWhenUpdateCommitsFirst() throws Exception {
		Long postId = createPost();
		// 원문 조회와 수정이 같은 시계 눈금에 들어와도 기준 시각이 확실히 다르도록 한다.
		jdbc.update("update posts set updated_at = updated_at - interval 1 second where id = ?", postId);
		var saved = saveEdit(postId);
		var before = service.getDraft(saved.draftId(), author.getId());
		var request = updateRequest(postId);
		var publishing = pauseBeforeParentLocks(saved);
		assertThat(update(postId, request).getResponse().getStatus()).isEqualTo(200);
		resume.countDown();

		assertBusinessError(publishing.get(15, SECONDS), DraftErrorCode.DRAFT_ORIGINAL_POST_CHANGED);
		assertThat(service.getDraft(saved.draftId(), author.getId())).isEqualTo(before);
		assertPost(postId, request.title(), request.content());
	}

	@Test
	@DisplayName("같은 원문의 두 수정안이 경합하면 먼저 발행한 내용과 나중 요청의 초안이 남는다")
	void preservesCompetingEditOfSamePost() throws Exception {
		Long postId = createPost();
		var pending = saveEdit(postId);
		var before = service.getDraft(pending.draftId(), author.getId());
		var other = saveEdit(postId);
		var winner = service.update(other.draftId(), author.getId(),
			new DraftRequest.Update(categoryId, "다른 수정안", "먼저 발행한 본문", other.version()));

		var publishing = pauseBeforeParentLocks(pending);
		assertThat(publish(winner).getResponse().getStatus()).isEqualTo(200);
		resume.countDown();

		assertBusinessError(publishing.get(15, SECONDS), DraftErrorCode.DRAFT_ORIGINAL_POST_CHANGED);
		assertPost(postId, "다른 수정안", "먼저 발행한 본문");
		assertThat(drafts.existsById(winner.draftId())).isFalse();
		assertThat(service.getDraft(pending.draftId(), author.getId())).isEqualTo(before);
	}

	@Test
	@DisplayName("이전 조회본으로 뒤늦게 보낸 일반 수정은 그 사이 커밋된 본문을 덮어쓰지 않는다")
	void rejectsUpdateBasedOnStalePost() throws Exception {
		Long postId = createPost();
		var snapshot = postService.getPost(postId);
		var current = new PostRequest(categoryId, "다른 탭", "최신 본문", snapshot.version());
		assertThat(update(postId, current).getResponse().getStatus()).isEqualTo(200);
		assertPost(postId, current.title(), current.content());

		var stale = new PostRequest(snapshot.category().id(), "제목만 수정", snapshot.content(), snapshot.version());
		var result = update(postId, stale);

		assertPostConflict(result, postId, current.title(), current.content());
	}

	@Test
	@DisplayName("부모 행 조회와 초안 잠금 사이에 재저장하면 발행을 거부하고 최신 초안을 보존한다")
	void rechecksDraftVersionAfterReadingParents() throws Exception {
		var saved = saveNewDraft();
		var pending = pauseBeforeParentLocks(saved);
		var updated = service.update(saved.draftId(), author.getId(),
			new DraftRequest.Update(null, "변경", "다른 탭 본문", saved.version()));
		resume.countDown();

		assertBusinessError(pending.get(15, SECONDS), DraftErrorCode.DRAFT_VERSION_CONFLICT);
		var current = service.getDraft(saved.draftId(), author.getId());
		assertThat(current.version()).isEqualTo(updated.version());
		assertThat(current.content()).isEqualTo("다른 탭 본문");
		assertThat(current.categoryId()).isNull();
		assertThat(posts.existsByCategoryId(categoryId)).isFalse();
	}

	@Test
	@DisplayName("발행이 먼저 카테고리를 잠그면 삭제는 게시글이 생긴 것을 확인하고 409로 거부된다")
	void publishesOrDeletesCategoryWithoutDeadlock() throws Exception {
		var saved = saveNewDraft();
		doAnswer(this::trackDeleteConnection).when(categories).findForUpdateById(categoryId);
		var result = publishBeforeDelete(saved, deleteCategory(), "categories", categoryId);

		assertThat(result.getResponse().getStatus()).isEqualTo(409);
		jsonPath("$.code").value("CATEGORY_003").match(result);
		assertThat(categories.existsById(categoryId)).isTrue();
		assertThat(jdbc.queryForList("select content from posts where user_id = ? and category_id = ?",
			String.class, author.getId(), categoryId)).containsExactly("발행 본문");
	}

	@Test
	@DisplayName("카테고리가 먼저 삭제되면 발행을 거부하고 카테고리 없는 초안을 보존한다")
	void keepsDraftWhenCategoryDeletedFirst() throws Exception {
		var saved = saveNewDraft();
		var result = deleteBeforePublish(saved, deleteCategory());

		assertBusinessError(result, PostErrorCode.CATEGORY_NOT_FOUND);
		assertThat(categories.existsById(categoryId)).isFalse();
		assertThat(posts.existsByCategoryId(categoryId)).isFalse();
		assertThat(jdbc.queryForObject("select count(*) from posts where user_id = ?", Long.class, author.getId()))
			.isZero();
		assertThat(preservedDraft(saved).categoryId()).isNull();
	}

	@Test
	@DisplayName("발행이 먼저 원문을 잠그면 이전 버전의 원문 삭제는 409로 거부된다")
	void publishesOrDeletesOriginalWithoutDeadlock() throws Exception {
		Long postId = createPost();
		var saved = saveEdit(postId);
		Long version = postService.getPost(postId).version();
		doAnswer(this::trackDeleteConnection).when(posts).deleteByIdAndVersion(postId, version);
		var result = publishBeforeDelete(saved, deletePost(postId), "posts", postId);

		assertPostConflict(result, postId, "수정안", "발행 본문");
		assertThat(postService.getPost(postId).version()).isEqualTo(version + 1);
	}

	@Test
	@DisplayName("댓글 일괄 삭제 후 수정안이 먼저 커밋되면 게시글 삭제를 거부하고 댓글도 복구한다")
	void rollsBackCommentDeletionWhenPublishCommitsBeforePostDelete() throws Exception {
		Long postId = createPost();
		var saved = saveEdit(postId);
		var comment = createComment(postId);
		doAnswer(this::pauseAfterCall).when(posts).deleteComments(postId);
		var deleting = workers.submit(() -> mvc.perform(deletePost(postId)).andReturn());
		assertThat(paused.await(10, SECONDS)).as("댓글 일괄 삭제 완료").isTrue();

		assertThat(publish(saved).getResponse().getStatus()).isEqualTo(200);
		resume.countDown();

		assertPostConflict(deleting.get(15, SECONDS), postId, "수정안", "발행 본문");
		assertThat(comments.findById(comment.getId()).orElseThrow().getContent()).isEqualTo("기존 댓글");
		assertThat(drafts.existsById(saved.draftId())).isFalse();
	}

	@Test
	@DisplayName("원문이 먼저 삭제되면 발행을 거부하고 원문 연결이 해제된 수정안을 보존한다")
	void keepsDraftWhenOriginalDeletedFirst() throws Exception {
		Long postId = createPost();
		var saved = saveEdit(postId);
		var comment = createComment(postId);
		var result = deleteBeforePublish(saved, deletePost(postId));

		assertBusinessError(result, DraftErrorCode.DRAFT_ORIGINAL_POST_DELETED);
		assertThat(posts.existsById(postId)).isFalse();
		assertThat(comments.existsById(comment.getId())).isFalse();
		assertThat(preservedDraft(saved).originalPostId()).isNull();
	}

	private Future<MvcResult> pauseBeforeParentLocks(DraftResponse.Saved saved) throws InterruptedException {
		doAnswer(this::pauseAfterCall).when(helper).findPublishTarget(saved.draftId(), author.getId(), saved.version());
		var publishing = workers.submit(() -> publish(saved));
		assertThat(paused.await(10, SECONDS)).as("발행할 초안의 부모 ID 조회").isTrue();
		return publishing;
	}

	private MvcResult deleteBeforePublish(DraftResponse.Saved saved, RequestBuilder deletion) throws Exception {
		var publishing = pauseBeforeParentLocks(saved);
		var result = mvc.perform(deletion).andReturn();
		assertThat(result.getResponse().getStatus()).isEqualTo(204);
		resume.countDown();
		return publishing.get(15, SECONDS);
	}

	private MvcResult publishBeforeDelete(DraftResponse.Saved saved, RequestBuilder deletion,
		String table, Long id) throws Exception {
		doAnswer(this::pauseAfterCall).when(helper).lockForPublish(saved.draftId(), author.getId(), saved.version());
		var publishing = workers.submit(() -> publish(saved));
		assertThat(paused.await(10, SECONDS)).as("초안 쓰기 잠금").isTrue();

		// 삭제 요청을 보내기 전에 발행 트랜잭션이 해당 부모 행을 잠갔는지 확인한다.
		String probe = "select id from " + table + " where id = ? for update skip locked";
		var unlocked = transaction.execute(status -> jdbc.queryForList(probe, Long.class, id));
		assertThat(unlocked).as(table + " 부모 행 잠금").isEmpty();

		var deleting = workers.submit(() -> mvc.perform(deletion).andReturn());
		Long connectionId = deletingConnection.get(5, SECONDS);
		await().alias(table + " 삭제 요청").atMost(5, SECONDS).until(() -> jdbc.queryForObject("""
			select count(*) from information_schema.processlist
			where id = ? and db = database() and info is not null
			""", Integer.class, connectionId) == 1);
		assertThat(deleting.isDone()).as("초안을 잠근 동안 부모 삭제는 아직 커밋되지 않아야 한다").isFalse();
		resume.countDown();
		assertThat(publishing.get(15, SECONDS).getResponse().getStatus()).isEqualTo(200);
		assertThat(drafts.existsById(saved.draftId())).isFalse();
		return deleting.get(15, SECONDS);
	}

	private Object trackDeleteConnection(InvocationOnMock call) throws Throwable {
		// 잠금을 요청할 연결만 관찰해 다른 테스트의 쿼리나 Hibernate의 SQL 별칭에 영향받지 않는다.
		deletingConnection.complete(jdbc.queryForObject("select connection_id()", Long.class));
		return invokeSpy(call);
	}

	private Object pauseAfterCall(InvocationOnMock call) throws Throwable {
		Object result = invokeSpy(call);
		assertThat(entityManager.isJoinedToTransaction()).isTrue();
		paused.countDown();
		assertThat(resume.await(15, SECONDS)).as("상대 트랜잭션 진행").isTrue();
		return result;
	}

	private Object invokeSpy(InvocationOnMock call) throws Throwable {
		// Spring Data 인터페이스는 스파이의 기본 응답이 실제 저장소 프록시에 위임한다.
		return mockingDetails(call.getMock()).getMockCreationSettings().getDefaultAnswer().answer(call);
	}

	private void assertBusinessError(MvcResult result, ErrorCode expected) throws Exception {
		assertThat(result.getResponse().getStatus()).isEqualTo(expected.getStatus().value());
		jsonPath("$.code").value(expected.getCode()).match(result);
		assertThat(result.getResolvedException()).isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(expected);
	}

	private void assertPostConflict(MvcResult result, Long postId, String title, String content) {
		assertAll(
			() -> assertThat(result.getResponse().getStatus()).isEqualTo(409),
			() -> jsonPath("$.code").value("POST_004").match(result),
			() -> assertPost(postId, title, content)
		);
	}

	private RequestBuilder deleteCategory() {
		return delete("/api/categories/{id}", categoryId).with(user("admin").roles("ADMIN"));
	}

	private RequestBuilder deletePost(Long postId) {
		return delete("/api/posts/{id}", postId).with(user(new CustomUserDetails(author)));
	}

	private PostRequest updateRequest(Long postId) {
		return new PostRequest(categoryId, "일반 수정", "일반 수정 본문", postService.getPost(postId).version());
	}

	private DraftResponse.Saved saveNewDraft() {
		return service.create(author.getId(),
			new DraftRequest.Create(UUID.randomUUID(), null, null, categoryId, "새 글", "발행 본문"));
	}

	private Long createPost() {
		return postService.create(author.getId(), new PostRequest(categoryId, "원제", "원문")).id();
	}

	private Comment createComment(Long postId) {
		return comments.save(Comment.builder().post(posts.findById(postId).orElseThrow())
			.user(author).content("기존 댓글").build());
	}

	private DraftResponse.Saved saveEdit(Long postId) {
		var preview = previews.openEdit(author.getId(), postId);
		return service.create(author.getId(), new DraftRequest.Create(preview.requestId(), postId,
			preview.basePostUpdatedAt(), categoryId, "수정안", "발행 본문"));
	}

	private MvcResult update(Long postId, PostRequest request) throws Exception {
		return mvc.perform(put("/api/posts/{id}", postId).with(user(new CustomUserDetails(author)))
			.contentType(APPLICATION_JSON).content(json.writeValueAsString(request))).andReturn();
	}

	private MvcResult publish(DraftResponse.Saved saved) throws Exception {
		return mvc.perform(post("/api/drafts/{id}/publish", saved.draftId()).with(user(new CustomUserDetails(author)))
			.contentType(APPLICATION_JSON).content(json.writeValueAsString(new DraftRequest.Publish(saved.version()))))
			.andReturn();
	}

	private DraftResponse.Detail preservedDraft(DraftResponse.Saved saved) {
		var draft = service.getDraft(saved.draftId(), author.getId());
		assertThat(draft.kind()).isEqualTo(saved.kind());
		assertThat(draft.version()).isEqualTo(saved.version());
		assertThat(draft.content()).isEqualTo("발행 본문");
		return draft;
	}

	private void assertPost(Long postId, String title, String content) {
		var post = posts.findById(postId).orElseThrow();
		assertThat(post).extracting(Post::getTitle, Post::getContent).containsExactly(title, content);
	}
}
