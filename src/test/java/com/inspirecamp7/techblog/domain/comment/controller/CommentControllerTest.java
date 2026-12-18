package com.inspirecamp7.techblog.domain.comment.controller;

import com.inspirecamp7.techblog.domain.comment.dto.CommentDTO;
import com.inspirecamp7.techblog.domain.comment.exception.CommentErrorCode;
import com.inspirecamp7.techblog.domain.comment.service.CommentService;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.exception.resolver.ConstraintViolationErrorResolver;
import com.inspirecamp7.techblog.global.security.SecurityConfig;
import com.inspirecamp7.techblog.global.security.details.CustomUserDetailsService;
import com.inspirecamp7.techblog.global.security.handler.JwtAccessDeniedHandler;
import com.inspirecamp7.techblog.global.security.handler.JwtAuthenticationEntryPoint;
import com.inspirecamp7.techblog.global.security.handler.SecurityErrorResponseWriter;
import com.inspirecamp7.techblog.global.security.jwt.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
//요청(Request)
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
//응답(Response)
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;


@WebMvcTest(controllers = CommentController.class, properties = {
        "jwt.secret=test-only-0123456789abcdefghijklmnopqrstuvwxyz-0123456789abcdefg",
        "jwt.access-token-expiration=1800000",
        "CORS_ALLOWED_ORIGINS=http://localhost:3000"
})
@Import({SecurityConfig.class, JwtTokenProvider.class, CustomUserDetailsService.class,
        JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class,
        SecurityErrorResponseWriter.class, ConstraintViolationErrorResolver.class})
class CommentControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtTokenProvider tokenProvider;

    //가짜 CommentService
    @MockitoBean
    CommentService commentService;

    //토큰 검사할 때 회원을 찾으므로 함께 Mock
    @MockitoBean
    UserRepository userRepository;

    //로그인한 회원(1번)의 토큰
    String token;

    @BeforeEach
    void setUp() {
        User writer = User.builder()
                .email("writer@test.com")
                .nickname("작성자")
                .password("password123")
                .build();
        //DB 에 저장하지 않아 id 가 비어 있으므로 직접 1번을 넣는다
        ReflectionTestUtils.setField(writer, "id", 1L);
        given(userRepository.findByEmail("writer@test.com")).willReturn(Optional.of(writer));

        token = "Bearer " + tokenProvider.createAccessToken("writer@test.com");
    }

    // ===== Helper =====
    private CommentDTO.Request request(String content) {
        return CommentDTO.Request.builder()
                .content(content)
                .build();
    }

    private CommentDTO.Response response(String content) {
        return CommentDTO.Response.builder()
                .id(10L)
                .content(content)
                .author(CommentDTO.AuthorResponse.builder().id(1L).nickname("작성자").build())
                .build();
    }

    @Nested
    @DisplayName("POST /api/posts/{postId}/comments")
    class Create {

        @Test
        @DisplayName("200 OK - 댓글을 등록한다")
        void createComment() throws Exception {
            given(commentService.createComment(eq(1L), any(CommentDTO.Request.class), eq(1L)))
                    .willReturn(response("새 댓글"));

            mockMvc.perform(post("/api/posts/{postId}/comments", 1L)
                            .header(AUTHORIZATION, token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "content": "새 댓글" }
                                    """))
                    .andDo(print())
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.id").value(10))
                    .andExpect(jsonPath("$.data.content").value("새 댓글"))
                    .andExpect(jsonPath("$.data.author.nickname").value("작성자"));

            //주소의 게시글 번호, 본문, 토큰의 회원 번호가 서비스로 넘어갔는지 확인
            verify(commentService).createComment(1L, request("새 댓글"), 1L);
        }

        @Test
        @DisplayName("400 Bad Request - 내용이 비어 있으면 서비스는 호출되지 않는다")
        void createComment_blank() throws Exception {
            mockMvc.perform(post("/api/posts/{postId}/comments", 1L)
                            .header(AUTHORIZATION, token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "content": "" }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("COMMON_001"))
                    .andExpect(jsonPath("$.errors.content").value("댓글 내용을 입력해 주세요."));

            verify(commentService, never()).createComment(any(), any(), any());
        }

        @Test
        @DisplayName("400 Bad Request - 10000자를 넘으면 검증 실패")
        void createComment_tooLong() throws Exception {
            String longContent = "a".repeat(10001);

            mockMvc.perform(post("/api/posts/{postId}/comments", 1L)
                            .header(AUTHORIZATION, token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "content": "%s" }
                                    """.formatted(longContent)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.content").value("댓글은 10000자 이하여야 합니다."));
        }

        @Test
        @DisplayName("401 Unauthorized - 토큰이 없으면 등록할 수 없다")
        void createComment_noToken() throws Exception {
            mockMvc.perform(post("/api/posts/{postId}/comments", 1L)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "content": "새 댓글" }
                                    """))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH_001"));

            verify(commentService, never()).createComment(any(), any(), any());
        }

        @Test
        @DisplayName("404 Not Found - 없는 게시글")
        void createComment_postNotFound() throws Exception {
            given(commentService.createComment(eq(99L), any(CommentDTO.Request.class), eq(1L)))
                    .willThrow(new BusinessException(PostErrorCode.NOT_FOUND));

            mockMvc.perform(post("/api/posts/{postId}/comments", 99L)
                            .header(AUTHORIZATION, token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "content": "새 댓글" }
                                    """))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("POST_002"));
        }
    }

    @Nested
    @DisplayName("PUT /api/comments/{commentId}")
    class Update {

        @Test
        @DisplayName("200 OK - 댓글을 수정한다")
        void updateComment() throws Exception {
            given(commentService.updateComment(eq(10L), any(CommentDTO.Request.class), eq(1L)))
                    .willReturn(response("수정 댓글"));

            mockMvc.perform(put("/api/comments/{commentId}", 10L)
                            .header(AUTHORIZATION, token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "content": "수정 댓글" }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.content").value("수정 댓글"));

            verify(commentService).updateComment(10L, request("수정 댓글"), 1L);
        }

        @Test
        @DisplayName("400 Bad Request - 수정 요청도 @Valid 검증을 한다")
        void updateComment_blank() throws Exception {
            mockMvc.perform(put("/api/comments/{commentId}", 10L)
                            .header(AUTHORIZATION, token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "content": "" }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.content").value("댓글 내용을 입력해 주세요."));

            verify(commentService, never()).updateComment(any(), any(), any());
        }

        @Test
        @DisplayName("403 Forbidden - 남의 댓글은 수정할 수 없다")
        void updateComment_forbidden() throws Exception {
            given(commentService.updateComment(eq(20L), any(CommentDTO.Request.class), eq(1L)))
                    .willThrow(new BusinessException(CommentErrorCode.COMMENT_FORBIDDEN));

            mockMvc.perform(put("/api/comments/{commentId}", 20L)
                            .header(AUTHORIZATION, token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "content": "남이 고친 댓글" }
                                    """))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("COMMENT_001"))
                    .andExpect(jsonPath("$.message").value("본인이 작성한 댓글만 수정·삭제할 수 있습니다."));
        }
    }

    @Nested
    @DisplayName("DELETE /api/comments/{commentId}")
    class Delete {

        @Test
        @DisplayName("204 No Content - 댓글을 삭제한다")
        void deleteComment() throws Exception {
            // void 메서드는 기본적으로 아무 일도 하지 않으므로 given 이 필요 없다

            mockMvc.perform(delete("/api/comments/{commentId}", 10L)
                            .header(AUTHORIZATION, token))
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));             // 204 는 본문이 없다

            verify(commentService).deleteComment(10L, 1L);
        }

        @Test
        @DisplayName("403 Forbidden - 남의 댓글은 삭제할 수 없다")
        void deleteComment_forbidden() throws Exception {
            willThrow(new BusinessException(CommentErrorCode.COMMENT_FORBIDDEN))
                    .given(commentService).deleteComment(20L, 1L);

            mockMvc.perform(delete("/api/comments/{commentId}", 20L)
                            .header(AUTHORIZATION, token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("COMMENT_001"));
        }

        @Test
        @DisplayName("404 Not Found - 없는 댓글 삭제")
        void deleteComment_notFound() throws Exception {
            willThrow(new BusinessException(CommentErrorCode.COMMENT_NOT_FOUND))
                    .given(commentService).deleteComment(99L, 1L);

            mockMvc.perform(delete("/api/comments/{commentId}", 99L)
                            .header(AUTHORIZATION, token))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("COMMENT_002"));
        }

    }

}