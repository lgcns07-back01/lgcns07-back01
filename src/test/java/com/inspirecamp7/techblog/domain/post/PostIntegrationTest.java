package com.inspirecamp7.techblog.domain.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.UUID;

import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;
import com.inspirecamp7.techblog.domain.comment.repository.CommentRepository;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.security.jwt.JwtTokenProvider;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PostIntegrationTest {

	@Autowired MockMvc mvc;
	@Autowired UserRepository users;
	@Autowired CategoryRepository categories;
	@Autowired CommentRepository comments;
	@Autowired JwtTokenProvider tokens;
	@Autowired EntityManager em;

	private User author;
	private Category category;
	private String token;

	@BeforeEach
	void setUp() {
		author = user();
		category = categories.save(new Category("Java-" + UUID.randomUUID()));
		token = bearer(author);
	}

	private User user() {
		String name = UUID.randomUUID().toString();
		return users.save(User.builder().email(name + "@example.com").nickname(name).password("unused").build());
	}

	private String bearer(User user) {
		return "Bearer " + tokens.createAccessToken(user.getEmail());
	}

	private String body(String title) {
		return """
			{"title":"%s","content":"본문","categoryId":%d}
			""".formatted(title, category.getId());
	}

	private long create(String title) throws Exception {
		String json = mvc.perform(post("/api/posts").header(AUTHORIZATION, token)
				.contentType(APPLICATION_JSON).content(body(title)))
			.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		Number id = JsonPath.read(json, "$.data.id");
		return id.longValue();
	}

	@Test
	void createCommentUpdateAndDelete() throws Exception {
		long id = create("Spring");
		String detail = mvc.perform(get("/api/posts/{id}", id))
			.andExpect(status().isOk()).andExpect(jsonPath("$.data.version").value(0))
			.andReturn().getResponse().getContentAsString();
		Number version = JsonPath.read(detail, "$.data.version");
		User reader = user();
		String response = mvc.perform(post("/api/posts/{id}/comments", id).header(AUTHORIZATION, bearer(reader))
				.contentType(APPLICATION_JSON).content("{\"content\":\"댓글\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.author.nickname").value(reader.getNickname()))
			.andReturn().getResponse().getContentAsString();
		Number commentId = JsonPath.read(response, "$.data.id");
		mvc.perform(put("/api/posts/{id}", id).header(AUTHORIZATION, token)
				.contentType(APPLICATION_JSON).content("""
					{"title":"수정","content":"본문","categoryId":%d,"version":%d}
					""".formatted(category.getId(), version)))
			.andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(id));
		em.flush();
		em.clear();
		mvc.perform(get("/api/posts/{id}", id))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.title").value("수정"))
			.andExpect(jsonPath("$.data.version").value(1))
			.andExpect(jsonPath("$.data.category.name").value(category.getName()))
			.andExpect(jsonPath("$.data.author.nickname").value(author.getNickname()))
			.andExpect(jsonPath("$.data.commentCount").value(1))
			.andExpect(jsonPath("$.data.comments[0].content").value("댓글"))
			.andExpect(jsonPath("$.data.comments[0].author.nickname").value(reader.getNickname()));
		mvc.perform(delete("/api/posts/{id}", id).header(AUTHORIZATION, token))
			.andExpect(status().isNoContent()).andExpect(content().string(""));
		em.flush();
		em.clear();
		assertThat(comments.existsById(commentId.longValue())).isFalse();
		assertThat(categories.existsById(category.getId())).isTrue();
		mvc.perform(get("/api/posts/{id}", id)).andExpect(status().isNotFound());
	}

	@Test
	void detailLoadsAuthorAndCategoryWithoutExtraQueries() throws Exception {
		long id = create("상세 조회");
		em.flush();
		em.clear();
		var stats = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
		boolean enabled = stats.isStatisticsEnabled();
		stats.setStatisticsEnabled(true);
		try {
			long before = stats.getPrepareStatementCount();
			mvc.perform(get("/api/posts/{id}", id))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.author.nickname").value(author.getNickname()))
				.andExpect(jsonPath("$.data.category.name").value(category.getName()))
				.andExpect(jsonPath("$.data.comments").isEmpty());
			assertThat(stats.getPrepareStatementCount() - before).isEqualTo(2L);
		} finally {
			stats.setStatisticsEnabled(enabled);
		}
	}

	@Test
	void publicSearchAndPaging() throws Exception {
		long first = create("Spring 10%");
		create("Spring 20%");
		create("Spring Boot");
		mvc.perform(post("/api/posts/{id}/comments", first).header(AUTHORIZATION, token)
				.contentType(APPLICATION_JSON).content("{\"content\":\"댓글\"}"))
			.andExpect(status().isOk());
		mvc.perform(get("/api/posts").param("categoryId", category.getId().toString())
				.param("userId", author.getId().toString()).param("keyword", "0%")
				.param("size", "1").param("sort", "createdAt,asc"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(2))
			.andExpect(jsonPath("$.data.totalPages").value(2))
			.andExpect(jsonPath("$.data.page").value(0))
			.andExpect(jsonPath("$.data.content[0].id").value(first))
			.andExpect(jsonPath("$.data.content[0].commentCount").value(1))
			.andExpect(jsonPath("$.data.content[0].content").doesNotExist());
		mvc.perform(get("/api/posts").param("userId", author.getId().toString())
				.param("size", "1").param("page", "1").param("keyword", "본문"))
			.andExpect(status().isOk()).andExpect(jsonPath("$.data.content[0].title").value("Spring 20%"));
		mvc.perform(get("/api/posts").param("userId", user().getId().toString()))
			.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(0));
	}

	@Test
	void writeRequiresLoginAndOnlyAuthorCanEditOrDelete() throws Exception {
		long id = create("원문");
		String other = bearer(user());
		mvc.perform(post("/api/posts")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/posts/{id}/comments", id)).andExpect(status().isUnauthorized());
		mvc.perform(put("/api/posts/{id}", id).header(AUTHORIZATION, other)
				.contentType(APPLICATION_JSON).content(body("변경"))).andExpect(status().isForbidden());
		mvc.perform(delete("/api/posts/{id}", id).header(AUTHORIZATION, other)).andExpect(status().isForbidden());
		mvc.perform(get("/api/posts/{id}", id)).andExpect(jsonPath("$.data.title").value("원문"));
	}

	@Test
	void updateRequiresVersion() throws Exception {
		long id = create("원문");
		mvc.perform(put("/api/posts/{id}", id).header(AUTHORIZATION, token)
				.contentType(APPLICATION_JSON).content(body("변경"))).andExpect(status().isBadRequest());
		mvc.perform(get("/api/posts/{id}", id)).andExpect(jsonPath("$.data.title").value("원문"));
	}

	@Test
	void invalidInput() throws Exception {
		mvc.perform(post("/api/posts").header(AUTHORIZATION, token)
				.contentType(APPLICATION_JSON).content(body(" "))).andExpect(status().isBadRequest());
		mvc.perform(get("/api/posts").param("size", "0")).andExpect(status().isBadRequest());
		mvc.perform(get("/api/posts").param("page", "-1")).andExpect(status().isBadRequest());
		mvc.perform(get("/api/posts").param("sort", "unknown,asc")).andExpect(status().isBadRequest());
	}
}
