package com.inspirecamp7.techblog.domain.draft.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;
import com.inspirecamp7.techblog.domain.draft.dto.DraftRequest;
import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse;
import com.inspirecamp7.techblog.domain.post.dto.PostRequest;
import com.inspirecamp7.techblog.domain.post.dto.PostResponse;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.security.details.CustomUserDetails;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("등록 직후 일반 편집기에서 직접 수정하거나 임시저장하는 HTTP 계약")
class DraftEditApiTest {

	private static final String PREVIEWS = "/api/drafts/edit-previews";
	private static final String RENEW = PREVIEWS + "/{requestId}/renew";

	@Autowired MockMvc mvc;
	@Autowired ObjectMapper json;
	@Autowired UserRepository users;
	@Autowired CategoryRepository categories;
	@Autowired JdbcTemplate jdbc;

	private CustomUserDetails author;
	private Long categoryId;

	@BeforeEach
	void createFixtures() {
		String name = UUID.randomUUID().toString();
		author = new CustomUserDetails(users.save(User.builder().nickname(name)
			.email(name + "@example.com").password("unused").build()));
		categoryId = categories.save(new Category("edit-" + name)).getId();
	}

	@AfterEach
	void removeFixtures() {
		// 최초 저장은 독립 트랜잭션을 사용하므로 테스트가 만든 작성자의 데이터만 정리한다.
		jdbc.update("delete from draft_edit_previews where user_id = ?", author.getId());
		jdbc.update("delete from drafts where user_id = ?", author.getId());
		jdbc.update("delete from posts where user_id = ?", author.getId());
		users.deleteById(author.getId());
		categories.deleteById(categoryId);
	}

	@Test
	@DisplayName("새 글을 그대로 수정할 때 게시글 버전이 빠지면 400, 편집 시작 버전 0을 보내면 200이다")
	void directlyUpdatesUnchangedPost() throws Exception {
		Long postId = registerPost();
		var preview = openEdit(postId);

		mvc.perform(put("/api/posts/{id}", postId).with(user(author)).contentType(APPLICATION_JSON)
			.content(json.writeValueAsBytes(postFields())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("COMMON_001"));

		var update = new PostRequest(preview.categoryId(), preview.title(), preview.content(), preview.postVersion());
		mvc.perform(put("/api/posts/{id}", postId).with(user(author)).contentType(APPLICATION_JSON)
			.content(json.writeValueAsBytes(update)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(postId));
	}

	@Test
	@DisplayName("같은 원문을 임의 UUID로 저장하면 거부하고 서버 UUID로 저장하면 기존 글에 발행한다")
	void savesAndPublishesUnchangedPost() throws Exception {
		Long postId = registerPost();
		var preview = openEdit(postId);
		mvc.perform(post("/api/drafts").with(user(author)).contentType(APPLICATION_JSON)
			.content(json.writeValueAsBytes(editRequest(preview, UUID.randomUUID()))))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("DRAFT_007"));

		mvc.perform(post(RENEW, preview.requestId()).with(user(author)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.requestId").value(preview.requestId().toString()))
			.andExpect(jsonPath("$.data.expiresAt").value(endsWith("Z")));

		var request = json.writeValueAsBytes(editRequest(preview, preview.requestId()));
		var result = mvc.perform(post("/api/drafts").with(user(author)).contentType(APPLICATION_JSON).content(request))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.kind").value("EDIT"))
			.andExpect(jsonPath("$.data.version").value(0))
			.andReturn();
		var saved = data(result, DraftResponse.Saved.class);

		mvc.perform(post(RENEW, preview.requestId()).with(user(author)))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("DRAFT_007"));
		mvc.perform(post("/api/drafts").with(user(author)).contentType(APPLICATION_JSON).content(request))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.draftId").value(saved.draftId()));
		mvc.perform(post("/api/drafts/{id}/publish", saved.draftId()).with(user(author))
			.contentType(APPLICATION_JSON).content(json.writeValueAsBytes(new DraftRequest.Publish(saved.version()))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.postId").value(postId));
	}

	@Test
	@DisplayName("공개 글을 조회할 수 있어도 미인증 사용자는 편집 기록을 발급하거나 연장할 수 없다")
	void requiresAuthenticationForBothActions() throws Exception {
		Long postId = registerPost();
		mvc.perform(get("/api/posts/{id}", postId))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.requestId").doesNotExist());
		mvc.perform(post(PREVIEWS).contentType(APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("postId", postId))))
			.andExpect(status().isUnauthorized());
		mvc.perform(post(RENEW, UUID.randomUUID())).andExpect(status().isUnauthorized());
		assertThat(jdbc.queryForObject("select count(*) from draft_edit_previews where user_id = ?",
			Integer.class, author.getId())).isZero();
	}

	@ParameterizedTest
	@ValueSource(strings = {"{}", "{\"postId\":null}", "{\"postId\":0}", "{\"postId\":-1}"})
	@DisplayName("편집 시작에는 양수인 게시글 번호가 필요하다")
	void rejectsInvalidPostId(String body) throws Exception {
		mvc.perform(post(PREVIEWS).with(user(author)).contentType(APPLICATION_JSON).content(body))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("COMMON_001"));
	}

	@Test
	@DisplayName("형식이 잘못된 연장 UUID와 존재하지 않는 조회 기록을 구분한다")
	void rejectsInvalidRenewal() throws Exception {
		mvc.perform(post(RENEW, "invalid").with(user(author)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("COMMON_001"));
		mvc.perform(post(RENEW, UUID.randomUUID()).with(user(author)))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("DRAFT_007"));
	}

	private Long registerPost() throws Exception {
		var result = mvc.perform(post("/api/posts").with(user(author)).contentType(APPLICATION_JSON)
			.content(json.writeValueAsBytes(postFields()))).andExpect(status().isCreated()).andReturn();
		return data(result, PostResponse.Id.class).id();
	}

	private Map<String, Object> postFields() {
		return Map.of("categoryId", categoryId, "title", "원제", "content", "원문");
	}

	private DraftResponse.EditPreview openEdit(Long postId) throws Exception {
		var result = mvc.perform(post(PREVIEWS).with(user(author)).contentType(APPLICATION_JSON)
			.content(json.writeValueAsBytes(Map.of("postId", postId))))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.originalPostId").value(postId))
			.andExpect(jsonPath("$.data.postVersion").value(0))
			.andExpect(jsonPath("$.data.categoryId").value(categoryId))
			.andExpect(jsonPath("$.data.title").value("원제"))
			.andExpect(jsonPath("$.data.content").value("원문"))
			.andExpect(jsonPath("$.data.expiresAt").value(endsWith("Z")))
			.andReturn();
		var preview = data(result, DraftResponse.EditPreview.class);
		assertThat(preview.requestId()).isNotNull();
		assertThat(preview.basePostUpdatedAt()).isNotNull();
		return preview;
	}

	private DraftRequest.Create editRequest(DraftResponse.EditPreview preview, UUID requestId) {
		return new DraftRequest.Create(requestId, preview.originalPostId(), preview.basePostUpdatedAt(),
			preview.categoryId(), preview.title(), preview.content());
	}

	private <T> T data(MvcResult result, Class<T> type) {
		return json.treeToValue(json.readTree(result.getResponse().getContentAsByteArray()).get("data"), type);
	}
}
