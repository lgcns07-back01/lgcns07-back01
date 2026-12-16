package com.inspirecamp7.techblog.domain.comment.controller;

import com.inspirecamp7.techblog.domain.comment.dto.CommentDTO;
import com.inspirecamp7.techblog.domain.comment.service.CommentService;
import com.inspirecamp7.techblog.global.response.ApiResponse;
import com.inspirecamp7.techblog.global.security.details.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    // TODO 게시글 엔티티 나오면 게시글별 댓글 목록 추가

    @PostMapping("/posts/{postId}/comments")
    public ResponseEntity<ApiResponse<CommentDTO.Response>> createComment(
            @PathVariable Long postId,
            @Valid @RequestBody CommentDTO.Request createRequest,
            @AuthenticationPrincipal CustomUserDetails userDetails) {

        CommentDTO.Response createComment = commentService.createComment(postId, createRequest, userDetails.getId());
        return ResponseEntity.ok(ApiResponse.of(createComment));
    }

    @PutMapping("/comments/{commentId}")
    public ResponseEntity<ApiResponse<CommentDTO.Response>> updateComment(
            @PathVariable Long commentId,
            @Valid @RequestBody CommentDTO.Request updateRequest,
            @AuthenticationPrincipal CustomUserDetails userDetails) {

        CommentDTO.Response updetedComment = commentService.updateComment(commentId, updateRequest, userDetails.getId());
        return ResponseEntity.ok(ApiResponse.of(updetedComment));
    }

    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<Void> deleteComment(
            @PathVariable Long commentId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        commentService.deleteComment(commentId, userDetails.getId());
        return ResponseEntity.noContent().build();
    }
}
