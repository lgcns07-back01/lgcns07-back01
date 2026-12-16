package com.inspirecamp7.techblog.domain.post.service;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;
import com.inspirecamp7.techblog.domain.comment.entity.Comment;
import com.inspirecamp7.techblog.domain.comment.repository.CommentRepository;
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
	private final CategoryRepository categoryRepository;
	private final UserRepository userRepository;
	private final CommentRepository commentRepository;

	@Transactional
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
		Post post = findPost(postId);
		List<CommentInfo> comments = postRepository.findComments(postId).stream().map(CommentInfo::from).toList();
		return Detail.from(post, comments);
	}

	@Transactional
	public Id update(Long postId, Long userId, PostRequest request) {
		Post post = findOwnedPost(postId, userId);
		post.update(findCategory(request.categoryId()), request.title(), request.content());
		return new Id(post.getId());
	}

	@Transactional
	public void delete(Long postId, Long userId) {
		findOwnedPost(postId, userId);
		postRepository.deleteComments(postId);
		postRepository.deleteById(postId);
	}

	@Transactional
	public CommentInfo addComment(Long postId, Long userId, String content) {
		Comment comment = new Comment(findPost(postId), findUser(userId), content);
		return CommentInfo.from(commentRepository.save(comment));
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

	private Category findCategory(Long categoryId) {
		return categoryRepository.findById(categoryId)
			.orElseThrow(() -> new BusinessException(PostErrorCode.CATEGORY_NOT_FOUND));
	}

	private User findUser(Long userId) {
		return userRepository.findById(userId)
			.orElseThrow(() -> new BusinessException(UserErrorCode.USER_NOT_FOUND));
	}
}
