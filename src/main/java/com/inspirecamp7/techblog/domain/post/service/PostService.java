package com.inspirecamp7.techblog.domain.post.service;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.PostCategoryRepository;
import com.inspirecamp7.techblog.domain.post.dto.PostRequest;
import com.inspirecamp7.techblog.domain.post.dto.PostResponse.*;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.exception.UserErrorCode;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.exception.CommonErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostService {

	private final PostRepository postRepository;
	private final PostCategoryRepository categoryRepository;
	private final UserRepository userRepository;

	/**
	 * 작성자와 카테고리를 확인한 뒤 게시글을 등록한다.
	 *
	 * <p>작성자 조회 후 카테고리 삭제가 커밋되면 MariaDB의 {@code REPEATABLE READ}에서는
	 * 카테고리 잠금 조회 시 오류 1020이 발생할 수 있다. {@code READ_COMMITTED}를 사용해
	 * 먼저 커밋된 삭제를 확인하고 {@link PostErrorCode#CATEGORY_NOT_FOUND}로 처리한다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public Id create(Long userId, PostRequest request) {
		Post post = new Post(findUser(userId), findCategory(request.categoryId()), request.title(), request.content());
		return new Id(postRepository.save(post).getId());
	}

	public PageData getPosts(int page, int size, String sort, String keyword, Long categoryId, Long userId) {
		if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE
				|| (categoryId != null && categoryId < 1) || (userId != null && userId < 1)) {
			throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
		}
		Sort.Direction direction = switch (sort) {
			case "createdAt,asc" -> Sort.Direction.ASC;
			case "createdAt,desc" -> Sort.Direction.DESC;
			default -> throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
		};
		PageRequest pageable = PageRequest.of(page, size, Sort.by(direction, "createdAt", "id"));
		String pattern = null;
		if (StringUtils.hasText(keyword)) {
			pattern = "%" + keyword.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
		}
		return PageData.from(postRepository.search(categoryId, userId, pattern, pageable)
			.map(row -> new Summary(row.getId(), row.getTitle(),
				new Author(row.getAuthorId(), row.getNickname()),
				new CategoryInfo(row.getCategoryId(), row.getCategoryName()),
				row.getCommentCount(), row.getCreatedAt(), row.getUpdatedAt())));
	}

	public Detail getPost(Long postId) {
		Post post = postRepository.findDetailById(postId)
			.orElseThrow(() -> new BusinessException(PostErrorCode.NOT_FOUND));
		List<CommentInfo> comments = postRepository.findComments(postId).stream().map(CommentInfo::from).toList();
		return Detail.from(post, comments);
	}

	/**
	 * 작성자 본인의 게시글을 수정한다.
	 *
	 * <p>작성자 권한을 확인하는 동안 변경 대상 카테고리가 삭제될 수 있다.
	 * {@link #create(Long, PostRequest)}와 동일하게 {@code READ_COMMITTED}를 사용해
	 * 삭제가 먼저 커밋된 경우 기존 게시글을 변경하지 않고 수정을 거부한다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public Id update(Long postId, Long userId, PostRequest request) {
		Post post = findOwnedPost(postId, userId);
		if (request.version() == null) {
			throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
		}
		if (!post.getVersion().equals(request.version())) {
			throw new BusinessException(PostErrorCode.VERSION_CONFLICT);
		}
		post.update(findCategory(request.categoryId()), request.title(), request.content());
		return new Id(post.getId());
	}

	// 발행이 먼저 커밋되면 MariaDB의 이전 스냅샷 오류(1020) 대신 DELETE의 버전 조건으로 충돌을 판별한다.
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void delete(Long postId, Long userId) {
		Long version = findOwnedPost(postId, userId).getVersion();
		postRepository.deleteComments(postId);
		// 댓글 일괄 삭제가 영속성 컨텍스트를 비워도 작성자 확인 당시의 버전만 삭제한다.
		if (postRepository.deleteByIdAndVersion(postId, version) == 0) {
			throw new BusinessException(PostErrorCode.VERSION_CONFLICT);
		}
	}

	private Post findOwnedPost(Long postId, Long userId) {
		Post post = findPost(postId);
		if (!post.isAuthor(userId)) {
			throw new BusinessException(PostErrorCode.NOT_AUTHOR);
		}
		return post;
	}

	private Post findPost(Long postId) {
		return postRepository.findById(postId)
			.orElseThrow(() -> new BusinessException(PostErrorCode.NOT_FOUND));
	}

	/**
	 * 게시글에 연결할 카테고리를 공유 잠금으로 조회한다.
	 *
	 * <p>일반 조회 후 게시글을 저장하기 전에 카테고리가 삭제되면 외래 키 제약을 위반한다.
	 * {@link PostCategoryRepository#findById(Long)}의 공유 잠금은 같은 카테고리를 참조하는
	 * 다른 게시글의 저장을 허용하면서, 카테고리 삭제에 필요한 쓰기 잠금은 이 트랜잭션이
	 * 끝날 때까지 대기시킨다.
	 */
	private Category findCategory(Long categoryId) {
		return categoryRepository.findById(categoryId)
			.orElseThrow(() -> new BusinessException(PostErrorCode.CATEGORY_NOT_FOUND));
	}

	private User findUser(Long userId) {
		return userRepository.findById(userId)
			.orElseThrow(() -> new BusinessException(UserErrorCode.USER_NOT_FOUND));
	}
}
