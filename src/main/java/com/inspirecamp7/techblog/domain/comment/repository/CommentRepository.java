package com.inspirecamp7.techblog.domain.comment.repository;

import com.inspirecamp7.techblog.domain.comment.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {

}
