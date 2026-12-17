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
	@Autowired PostService postService;
	@Autowired CategoryRepository categories;
	@Autowired PostRepository posts;
	@Autowired EntityManager em;
	@MockitoSpyBean CategoryService categoryService;
	@MockitoSpyBean UserRepository users;

	private Long categoryId;
	private Long userId;
	private Long postId;

	@BeforeEach
	void createFixtures() {
		String name = UUID.randomUUID().toString().substring(0, 16);
		categoryId = categories.save(new Category(name)).getId();
		userId = users.save(User.builder().email(name + "@example.com").nickname(name).password("unused").build())
			.getId();
	}

	private void withTransactionSuspended(Runnable action) {
		// 상대 서비스가 자신의 격리 수준으로 새 트랜잭션을 시작하고 커밋하도록 한다.
		TransactionTemplate template = new TransactionTemplate(transactionManager);
		template.setPropagationBehavior(TransactionDefinition.PROPAGATION_NOT_SUPPORTED);
		template.executeWithoutResult(status -> action.run());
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
	void deleteSeesPostCommittedAfterFirstRead() {
		// 삭제 서비스가 시작한 트랜잭션에서 첫 조회와 카테고리 쓰기 잠금 사이에 게시글을 커밋한다.
		doAnswer(invocation -> {
			assertThat(em.isJoinedToTransaction()).isTrue();
			assertThat(categories.existsById(categoryId)).isTrue();
			withTransactionSuspended(() ->
				postId = postService.create(userId, new PostRequest(categoryId, "제목", "본문")).id());
			return invocation.callRealMethod();
		}).when(categoryService).deleteCategory(categoryId);

		assertThatThrownBy(() -> categoryService.deleteCategory(categoryId))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(CategoryErrorCode.CATEGORY_IN_USE);

		assertThat(categories.existsById(categoryId)).isTrue();
		assertThat(posts.findById(postId).orElseThrow().getCategory().getId()).isEqualTo(categoryId);
	}

	@Test
	void postSeesCategoryDeletedAfterSnapshot() {
		// 실제 게시글 저장 트랜잭션의 작성자 조회와 카테고리 조회 사이에 삭제를 커밋한다.
		doAnswer(invocation -> {
			User author = em.find(User.class, userId);
			withTransactionSuspended(() -> categoryService.deleteCategory(categoryId));
			return Optional.of(author);
		}).when(users).findById(userId);

		assertThatThrownBy(() -> postService.create(userId, new PostRequest(categoryId, "제목", "본문")))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(PostErrorCode.CATEGORY_NOT_FOUND);
	}
}
