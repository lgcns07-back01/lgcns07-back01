package com.inspirecamp7.techblog.domain.comment.repository;

import com.inspirecamp7.techblog.domain.comment.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {

    // TODO 게시글 엔티티 생성된 것 확인 후 게시글 별 댓글 목록 쿼리 추가

}
