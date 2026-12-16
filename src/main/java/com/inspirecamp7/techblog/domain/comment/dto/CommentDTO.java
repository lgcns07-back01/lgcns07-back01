package com.inspirecamp7.techblog.domain.comment.dto;

import com.inspirecamp7.techblog.domain.comment.entity.Comment;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

public class CommentDTO {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Request {
        @NotBlank(message = "댓글 내용을 입력해 주세요.")
        // 작성 사이즈 확정 후 글자수 기재 후 주석 해제
//        @Size(max = N, message = "댓글은 N자 이하여야 합니다.")
        private String content;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Response {
        private Long id;
        private String content;
        private AuthorResponse author;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;

        public static Response fromEntity(Comment comment) {
            return Response.builder()
                    .id(comment.getId())
                    .content(comment.getContent())
                    .author(AuthorResponse.fromEntity(comment.getUser()))
                    .createdAt(comment.getCreatedAt())
                    .updatedAt(comment.getUpdatedAt())
                    .build();
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AuthorResponse {
        private Long id;
        private String nickname;

        public static AuthorResponse fromEntity(User user) {
            return AuthorResponse.builder()
                    .id(user.getId())
                    .nickname(user.getNickname())
                    .build();
        }
    }
}
