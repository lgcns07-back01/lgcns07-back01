package com.inspirecamp7.techblog.domain.categories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doAnswer;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.exception.CategoryErrorCode;
import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;
import com.inspirecamp7.techblog.domain.categories.service.CategoryService;
import com.inspirecamp7.techblog.domain.post.dto.PostRequest;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.domain.post.service.PostService;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;

import jakarta.persistence.EntityManager;

@SpringBootTest
@WithMockUser(roles = "ADMIN")
class CategoryConcurrencyTest {

	@Autowired PlatformTransactionManager transactionManager;
	@Autowired CategoryService categoryService;
	@Autowired PostService postService;
	@Autowired CategoryRepository categories;
	@Autowired PostRepository posts;
	@Autowired EntityManager em;
	@MockitoSpyBean UserRepository users;

	private TransactionTemplate otherTransaction;
	private Long categoryId;
	private Long userId;
	private Long postId;

	@BeforeEach
	void createFixtures() {
		otherTransaction = new TransactionTemplate(transactionManager);
		otherTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		String name = UUID.randomUUID().toString().substring(0, 16);
		otherTransaction.executeWithoutResult(status -> {
			categoryId = categories.save(new Category(name)).getId();
			userId = users.save(User.builder().email(name + "@example.com").nickname(name).password("unused").build())
				.getId();
		});
	}

	@AfterEach
	void removeCommittedFixtures() {
		if (postId != null) {
			posts.deleteById(postId);
		}
		if (categoryId != null) {
			categories.deleteById(categoryId);
		}
		if (userId != null) {
			users.deleteById(userId);
		}
	}

	@Test
	void deleteSeesPostCommittedAfterSnapshot() {
		assertThatThrownBy(() -> new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
			// 조회 시점을 고정한 후 다른 트랜잭션에서 게시글을 먼저 커밋한다.
			assertThat(categories.existsById(categoryId)).isTrue();
			otherTransaction.executeWithoutResult(inner ->
				postId = postService.create(userId, new PostRequest(categoryId, "제목", "본문")).id());
			categoryService.deleteCategory(categoryId);
		}))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(CategoryErrorCode.CATEGORY_IN_USE);
	}

	@Test
	void postSeesCategoryDeletedAfterSnapshot() {
		// 실제 게시글 저장 트랜잭션의 작성자 조회와 카테고리 조회 사이에 삭제를 커밋한다.
		doAnswer(invocation -> {
			User author = em.find(User.class, userId);
			otherTransaction.executeWithoutResult(status -> categoryService.deleteCategory(categoryId));
			return Optional.of(author);
		}).when(users).findById(userId);

		assertThatThrownBy(() -> postService.create(userId, new PostRequest(categoryId, "제목", "본문")))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(PostErrorCode.CATEGORY_NOT_FOUND);
	}
}
