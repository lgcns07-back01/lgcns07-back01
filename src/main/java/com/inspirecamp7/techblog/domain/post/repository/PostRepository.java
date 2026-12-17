package com.inspirecamp7.techblog.domain.post.repository;

import java.time.LocalDateTime;
import java.util.List;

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

	@Query("select c from Comment c join fetch c.user where c.post.id = :postId order by c.createdAt, c.id")
	List<Comment> findComments(@Param("postId") Long postId);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from Comment c where c.post.id = :postId")
	void deleteComments(@Param("postId") Long postId);

	/**
	 * 카테고리 삭제 전에 해당 카테고리를 참조하는 게시글이 있는지 확인한다.
	 *
	 * <p>MariaDB의 {@code REPEATABLE READ}에서 일반 조회는 기존 스냅샷 이후에
	 * 커밋된 게시글을 놓칠 수 있다. 카테고리 행에 쓰기 잠금을 건 뒤 게시글을
	 * 공유 잠금으로 조회해, 외래 키 위반이 발생하기 전에 삭제를 거부할 수 있게 한다.
	 *
	 * @param categoryId 삭제할 카테고리 ID
	 * @return 해당 카테고리를 참조하는 게시글이 하나라도 있으면 {@code true}
	 */
	@Lock(LockModeType.PESSIMISTIC_READ)
	boolean existsByCategoryId(Long categoryId);
}
