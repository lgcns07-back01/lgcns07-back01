package com.inspirecamp7.techblog.domain.categories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;
import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CategoryIntegrationTest {

	private static final String CATEGORIES = "/api/categories";
	private static final String CATEGORY = CATEGORIES + "/{id}";

	@Autowired MockMvc mvc;
	@Autowired CategoryRepository categories;

	private String uniqueName() {
		return UUID.randomUUID().toString().substring(0, 16);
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
}
