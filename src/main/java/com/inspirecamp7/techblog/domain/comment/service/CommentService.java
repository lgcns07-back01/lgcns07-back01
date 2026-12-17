package com.inspirecamp7.techblog.domain.comment.service;

import com.inspirecamp7.techblog.domain.comment.dto.CommentDTO;
import com.inspirecamp7.techblog.domain.comment.entity.Comment;
import com.inspirecamp7.techblog.domain.comment.exception.CommentErrorCode;
import com.inspirecamp7.techblog.domain.comment.repository.CommentRepository;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.exception.UserErrorCode;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CommentService {

    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final PostRepository postRepository;

    @Transactional
    public CommentDTO.Response createComment(Long postId, CommentDTO.Request request, Long userId) {

        // 게시글 번호로 게시글 찾기. 없으면 404
        Post post = postRepository.findById(postId).orElseThrow(() -> new BusinessException(PostErrorCode.NOT_FOUND));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(UserErrorCode.USER_NOT_FOUND));

        Comment comment = Comment.builder()
                .content(request.getContent())
                //댓글 쓴 회원 저장
                .user(user)
                //댓글 달린 게시글 저장
                .post(post)
                .build();

        Comment savedComment = commentRepository.save(comment);
        return CommentDTO.Response.fromEntity(savedComment);
    }

    //작성자 본인만 수정 가능
    @Transactional
    public CommentDTO.Response updateComment(Long id, CommentDTO.Request request, Long userId) {

        Comment comment = commentRepository.findById(id)
                .orElseThrow(() -> new BusinessException(CommentErrorCode.COMMENT_NOT_FOUND));

        if (!comment.getUser().getId().equals(userId)) {
            throw new BusinessException(CommentErrorCode.COMMENT_FORBIDDEN);
        }

        comment.setContent(request.getContent());

        Comment updatedComment = commentRepository.saveAndFlush(comment);
        return CommentDTO.Response.fromEntity(updatedComment);
    }

    @Transactional
    public void deleteComment(Long id, Long userId) {

        Comment comment = commentRepository.findById(id)
                .orElseThrow(() -> new BusinessException(CommentErrorCode.COMMENT_NOT_FOUND));

        if (!comment.getUser().getId().equals(userId)) {
            throw new BusinessException(CommentErrorCode.COMMENT_FORBIDDEN);
        }

        commentRepository.deleteById(id);
    }
}