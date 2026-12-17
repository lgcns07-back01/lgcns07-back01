package com.inspirecamp7.techblog.domain.post.dto;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;

import com.inspirecamp7.techblog.domain.comment.entity.Comment;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.user.entitiy.User;

public class PostResponse {

	public record Id(Long id) {}

	public record Author(Long id, String nickname) {
		static Author from(User user) {
			return new Author(user.getId(), user.getNickname());
		}
	}

	public record CategoryInfo(Long id, String name) {}

	public record Summary(Long id, String title, Author author, CategoryInfo category,
		long commentCount, LocalDateTime createdAt, LocalDateTime updatedAt) {}

	public record PageData(List<Summary> content, int page, int size, long totalElements,
		int totalPages, boolean first, boolean last) {
		public static PageData from(Page<Summary> page) {
			return new PageData(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(),
				page.getTotalPages(), page.isFirst(), page.isLast());
		}
	}

	public record CommentInfo(Long id, String content, Author author,
		LocalDateTime createdAt, LocalDateTime updatedAt) {
		public static CommentInfo from(Comment comment) {
			return new CommentInfo(comment.getId(), comment.getContent(), Author.from(comment.getUser()),
				comment.getCreatedAt(), comment.getUpdatedAt());
		}
	}

	public record Detail(Long id, String title, String content, Author author, CategoryInfo category,
		long commentCount, List<CommentInfo> comments, LocalDateTime createdAt, LocalDateTime updatedAt, Long version) {
		public static Detail from(Post post, List<CommentInfo> comments) {
			CategoryInfo category = new CategoryInfo(post.getCategory().getId(), post.getCategory().getName());
			return new Detail(post.getId(), post.getTitle(), post.getContent(), Author.from(post.getUser()),
				category, comments.size(), comments, post.getCreatedAt(), post.getUpdatedAt(), post.getVersion());
		}
	}
}
