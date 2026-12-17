package com.inspirecamp7.techblog.domain.comment.controller;

import com.inspirecamp7.techblog.domain.comment.dto.CommentDTO;
import com.inspirecamp7.techblog.domain.comment.entity.Comment;
import com.inspirecamp7.techblog.domain.comment.service.CommentService;
import com.inspirecamp7.techblog.domain.post.service.PostService;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.domain.user.service.UserService;
import com.inspirecamp7.techblog.global.exception.resolver.ConstraintViolationErrorResolver;
import com.inspirecamp7.techblog.global.security.SecurityConfig;
import com.inspirecamp7.techblog.global.security.details.CustomUserDetailsService;
import com.inspirecamp7.techblog.global.security.handler.JwtAccessDeniedHandler;
import com.inspirecamp7.techblog.global.security.handler.JwtAuthenticationEntryPoint;
import com.inspirecamp7.techblog.global.security.handler.SecurityErrorResponseWriter;
import com.inspirecamp7.techblog.global.security.jwt.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

@WebMvcTest(controllers = CommentController.class, properties = {
        "jwt.secret=" + CommentControllerTest.TEST_SECRET, "jwt.access-token-expiration=1800000",
        "CORS_ALLOWED_ORIGINS=http://localhost:3000,https://blog.example.org"
        })
@Import({SecurityConfig.class,
        JwtTokenProvider.class, CustomUserDetailsService.class, JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class, SecurityErrorResponseWriter.class, ConstraintViolationErrorResolver.class})
class CommentControllerTest {

    static final String TEST_SECRET =
            "test-only-0123456789abcdefghijklmnopqrstuvwxyz-0123456789abcdefg";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @MockitoBean
    private CommentService commentService;

    @MockitoBean
    private UserRepository userRepository;

    String token;

    private User mockUser() {
        User user = User.builder().
    }


    //테스트용 응답데이터 생성
    private CommentDTO.Response cResponse() {
        return CommentDTO.Response.builder()
                .id(1L)
                .content("테스트 댓글")
                .userCount(2L)
                .users(List.of())
                .build();
    }

}

