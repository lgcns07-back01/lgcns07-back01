package com.inspirecamp7.techblog.domain.post.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.inspirecamp7.techblog.domain.comment.entity.Comment;
import com.inspirecamp7.techblog.domain.post.entity.Post;

import jakarta.persistence.LockModeType;

public interface PostRepository extends JpaRepository<Post, Long> {

	@Lock(LockModeType.PESSIMISTIC_READ)
	Optional<Post> findForDraftById(Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Post> findForUpdateById(Long id);

	interface SummaryRow {
		Long getId();
		String getTitle();
		Long getAuthorId();
		String getNickname();
		Long getCategoryId();
		String getCategoryName();
		long getCommentCount();
		LocalDateTime getCreatedAt();
		LocalDateTime getUpdatedAt();
	}

	String FILTER = """
		 from Post p
		 where (:categoryId is null or p.category.id = :categoryId)
		   and (:userId is null or p.user.id = :userId)
		   and (:keyword is null or lower(p.title) like lower(:keyword) escape '!'
		        or lower(p.content) like lower(:keyword) escape '!')
		""";

	// 본문과 댓글 전체를 불러오지 않고 각 게시글의 댓글 수만 조회한다.
	@Query(value = """
		select p.id as id, p.title as title, p.user.id as authorId, p.user.nickname as nickname,
		       p.category.id as categoryId, p.category.name as categoryName,
		       (select count(c) from Comment c where c.post = p) as commentCount,
		       p.createdAt as createdAt, p.updatedAt as updatedAt
		""" + FILTER, countQuery = "select count(p)" + FILTER)
	Page<SummaryRow> search(@Param("categoryId") Long categoryId, @Param("userId") Long userId,
		@Param("keyword") String keyword, Pageable pageable);

	@Query("""
		select p from Post p
		join fetch p.user
		join fetch p.category
		where p.id = :postId
		""")
	Optional<Post> findDetailById(@Param("postId") Long postId);

	@Query("select c from Comment c join fetch c.user where c.post.id = :postId order by c.createdAt, c.id")
	List<Comment> findComments(@Param("postId") Long postId);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from Comment c where c.post.id = :postId")
	void deleteComments(@Param("postId") Long postId);

	@Modifying
	@Query("delete from Post p where p.id = :postId and p.version = :version")
	int deleteByIdAndVersion(@Param("postId") Long postId, @Param("version") Long version);

	boolean existsByCategoryId(Long categoryId);
}
