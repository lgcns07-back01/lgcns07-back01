package com.inspirecamp7.techblog.domain.categories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CategoryIntegrationTest {

	private static final String CATEGORIES = "/api/categories";
	private static final String CATEGORY = CATEGORIES + "/{id}";

	@Autowired MockMvc mvc;
	@Autowired CategoryRepository categories;
	@Autowired PostRepository posts;
	@Autowired UserRepository users;
	@Autowired EntityManager em;

	private String uniqueName() {
		return UUID.randomUUID().toString().substring(0, 16);
	}

	private String body(String name) {
		return "{\"name\":\"" + name + "\"}";
	}

	private Post createPost(Category category) {
		String name = uniqueName();
		User author = users.save(User.builder()
			.email(name + "@example.com").nickname(name).password("unused").build());
		return posts.save(new Post(author, category, "제목", "본문"));
	}

	@Test
	void publicListIsOrderedByName() throws Exception {
		String prefix = uniqueName();
		categories.save(new Category(prefix + "B"));
		categories.save(new Category(prefix + "A"));

		String json = mvc.perform(get(CATEGORIES))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data").isArray())
			.andReturn().getResponse().getContentAsString();

		List<String> names = JsonPath.read(json, "$.data[*].name");
		assertThat(names).containsSubsequence(prefix + "A", prefix + "B");
	}

	@Test
	void publicDetailIncludesAuditDates() throws Exception {
		Category category = categories.save(new Category(uniqueName()));

		mvc.perform(get(CATEGORY, category.getId()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(category.getId()))
			.andExpect(jsonPath("$.data.name").value(category.getName()))
			.andExpect(jsonPath("$.data.createdAt").isNotEmpty())
			.andExpect(jsonPath("$.data.updatedAt").isNotEmpty());
	}

	@Test
	void missingCategoryReturnsNotFound() throws Exception {
		mvc.perform(get(CATEGORY, Long.MAX_VALUE))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("CATEGORY_002"));
	}

	@ParameterizedTest
	@ValueSource(strings = {"0", "-1", "abc", "9223372036854775808"})
	void invalidIdReturnsBadRequestWithoutLogin(String id) throws Exception {
		mvc.perform(get(CATEGORY, id))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("COMMON_001"));
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void createAndRenameKeepPostLinkedAndReturnUpdatedTime() throws Exception {
		String name = uniqueName();
		String created = mvc.perform(post(CATEGORIES).contentType(APPLICATION_JSON).content(body(" " + name + " ")))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.name").value(name))
			.andReturn().getResponse().getContentAsString();
		Number id = JsonPath.read(created, "$.data.id");
		Post post = createPost(categories.findById(id.longValue()).orElseThrow());
		em.flush();
		em.clear();

		String newName = uniqueName();
		String updated = mvc.perform(put(CATEGORY, id).contentType(APPLICATION_JSON).content(body(" " + newName + " ")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(id))
			.andExpect(jsonPath("$.data.name").value(newName))
			.andReturn().getResponse().getContentAsString();
		LocalDateTime before = LocalDateTime.parse(JsonPath.read(created, "$.data.updatedAt"));
		LocalDateTime after = LocalDateTime.parse(JsonPath.read(updated, "$.data.updatedAt"));
		assertThat(after).isAfter(before);
		em.clear();

		mvc.perform(get("/api/posts/{id}", post.getId()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.category.id").value(id))
			.andExpect(jsonPath("$.data.category.name").value(newName));
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void updatingToOwnNameIsAllowed() throws Exception {
		Category category = categories.save(new Category(uniqueName()));
		mvc.perform(put(CATEGORY, category.getId()).contentType(APPLICATION_JSON).content(body(category.getName())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.name").value(category.getName()));
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void duplicateNameIsRejectedOnCreateAndUpdate() throws Exception {
		Category original = categories.save(new Category(uniqueName()));
		Category other = categories.save(new Category(uniqueName()));
		String duplicate = body(" " + other.getName() + " ");

		mvc.perform(post(CATEGORIES).contentType(APPLICATION_JSON).content(duplicate))
			.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATEGORY_001"));
		mvc.perform(put(CATEGORY, original.getId()).contentType(APPLICATION_JSON).content(duplicate))
			.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATEGORY_001"));
		em.flush();
		em.clear();
		assertThat(categories.findById(original.getId()).orElseThrow().getName()).isEqualTo(original.getName());
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void updatingMissingCategoryReturnsNotFound() throws Exception {
		mvc.perform(put(CATEGORY, Long.MAX_VALUE).contentType(APPLICATION_JSON).content(body(uniqueName())))
			.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("CATEGORY_002"));
	}

	@ParameterizedTest
	@WithMockUser(roles = "ADMIN")
	@ValueSource(strings = {"{}", "{\"name\":null}", "{\"name\":\"   \"}", "{\"name\":\"1234567890123456789012345678901\"}"})
	void invalidNamesAreRejectedOnCreateAndUpdate(String invalid) throws Exception {
		Category category = categories.save(new Category(uniqueName()));
		mvc.perform(post(CATEGORIES).contentType(APPLICATION_JSON).content(invalid))
			.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").isNotEmpty());
		mvc.perform(put(CATEGORY, category.getId()).contentType(APPLICATION_JSON).content(invalid))
			.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").isNotEmpty());
	}

	@Test
	void anonymousWritesRequireLogin() throws Exception {
		mvc.perform(post(CATEGORIES).contentType(APPLICATION_JSON).content(body(uniqueName())))
			.andExpect(status().isUnauthorized());
		mvc.perform(put(CATEGORY, 1).contentType(APPLICATION_JSON).content(body(uniqueName())))
			.andExpect(status().isUnauthorized());
		mvc.perform(delete(CATEGORY, 1)).andExpect(status().isUnauthorized());
	}

	@Test
	@WithMockUser
	void regularUsersCannotWrite() throws Exception {
		Category category = categories.save(new Category(uniqueName()));
		mvc.perform(post(CATEGORIES).contentType(APPLICATION_JSON).content(body(uniqueName())))
			.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("AUTH_004"));
		mvc.perform(put(CATEGORY, category.getId()).contentType(APPLICATION_JSON).content(body(uniqueName())))
			.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("AUTH_004"));
		mvc.perform(delete(CATEGORY, category.getId()))
			.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("AUTH_004"));
		assertThat(categories.existsById(category.getId())).isTrue();
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void deletingUnusedCategoryReturnsNoContentThenNotFound() throws Exception {
		Category category = categories.save(new Category(uniqueName()));

		mvc.perform(delete(CATEGORY, category.getId()))
			.andExpect(status().isNoContent()).andExpect(content().string(""));
		em.flush();
		em.clear();
		assertThat(categories.existsById(category.getId())).isFalse();
		mvc.perform(delete(CATEGORY, category.getId()))
			.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("CATEGORY_002"));
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void deletingUsedCategoryPreservesCategoryAndPost() throws Exception {
		Category category = categories.save(new Category(uniqueName()));
		Post post = createPost(category);
		em.flush();
		em.clear();

		mvc.perform(delete(CATEGORY, category.getId()))
			.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATEGORY_003"));
		em.flush();
		em.clear();
		assertThat(categories.existsById(category.getId())).isTrue();
		assertThat(posts.findById(post.getId()).orElseThrow().getCategory().getId()).isEqualTo(category.getId());
	}
}
