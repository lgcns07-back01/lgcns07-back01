package com.inspirecamp7.techblog.ai.chat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.inspirecamp7.techblog.ai.chat.dto.ChatResponseData;
import com.inspirecamp7.techblog.ai.chat.dto.ChatResponseData.DocumentSourceDto;
import com.inspirecamp7.techblog.ai.chat.dto.EditorSnapshot;
import com.inspirecamp7.techblog.ai.chat.dto.DocumentSearchResponseData;
import com.inspirecamp7.techblog.ai.exception.AiErrorCode;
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

// POST /api/ai/chat 의 상태 코드와 응답 모양을 확인한다. ChatService 는 가짜라서 OpenAI 를 부르지 않는다
@WebMvcTest(controllers = ChatController.class, properties = {
        "jwt.secret=test-only-0123456789abcdefghijklmnopqrstuvwxyz",
        "jwt.access-token-expiration=1800000",
        "CORS_ALLOWED_ORIGINS=http://localhost:3000"
})
@Import({SecurityConfig.class, JwtTokenProvider.class, CustomUserDetailsService.class,
        JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class, SecurityErrorResponseWriter.class})
class ChatControllerTest {

    private static final String EMAIL = "tester@example.org";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @MockitoBean
    private ChatService chatService;

    @MockitoBean
    private DocumentSearchService documentSearchService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private ConstraintViolationErrorResolver constraintResolver;

    @BeforeEach
    void setUp() {
        User user = User.builder().email(EMAIL).nickname("tester").password("unused").build();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
    }

    @Test
    @DisplayName("정상 질문이면 200과 답변, 출처를 준다")
    void returnsAnswerWithSources() throws Exception {
        when(chatService.chat("비밀번호는 어떻게 저장해?", "chat-1")).thenReturn(new ChatResponseData(
                "PasswordEncoder를 사용합니다.",
                List.of(new DocumentSourceDto("password-storage.adoc", "spring-security", "7.0.9")),
                null));

        ask("""
                {"question":"비밀번호는 어떻게 저장해?","conversationId":"chat-1"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.answer").value("PasswordEncoder를 사용합니다."))
                .andExpect(jsonPath("$.data.sources[0].tech").value("spring-security"));
    }

    @Test
    @DisplayName("빈 질문이면 AI를 부르지 않고 400을 준다")
    void rejectsBlankQuestion() throws Exception {
        ask("""
                {"question":"   "}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.question").exists());

        verifyNoInteractions(chatService);
    }

    @Test
    @DisplayName("질문이 1000자를 넘으면 AI를 부르지 않고 400을 준다")
    void rejectsTooLongQuestion() throws Exception {
        ask("{\"question\":\"" + "가".repeat(1001) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.question").exists());

        verifyNoInteractions(chatService);
    }

    @Test
    @DisplayName("글쓰기 화면의 본문은 질문과 따로 받아 1000자를 넘어도 된다")
    void acceptsLongEditorContent() throws Exception {
        String content = "가".repeat(3000);
        when(chatService.chat("더 쉽게 고쳐 줘", "chat-1", new EditorSnapshot("제목", content)))
                .thenReturn(new ChatResponseData("고쳤습니다.", List.of(), null));

        ask("{\"question\":\"더 쉽게 고쳐 줘\",\"conversationId\":\"chat-1\",\"editor\":{\"title\":\"제목\",\"content\":\""
                + content + "\"}}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.answer").value("고쳤습니다."));
    }

    @Test
    @DisplayName("글쓰기 화면의 본문이 4000자를 넘으면 AI를 부르지 않고 400을 준다")
    void rejectsTooLongEditorContent() throws Exception {
        ask("{\"question\":\"고쳐 줘\",\"editor\":{\"title\":\"제목\",\"content\":\"" + "가".repeat(4001) + "\"}}")
                .andExpect(status().isBadRequest());

        verifyNoInteractions(chatService);
    }

    @Test
    @DisplayName("로그인하지 않으면 401을 준다")
    void requiresLogin() throws Exception {
        mvc.perform(post("/api/ai/chat").contentType(MediaType.APPLICATION_JSON).content("""
                        {"question":"안녕"}
                        """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_001"));

        verifyNoInteractions(chatService);
    }

    @Test
    @DisplayName("AI 답변에 실패하면 502와 AI_001을 준다")
    void returnsBadGatewayWhenAiFails() throws Exception {
        when(chatService.chat(any(), any())).thenThrow(new BusinessException(AiErrorCode.AI_RESPONSE_FAILED));

        ask("""
                {"question":"안녕"}
                """)
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("AI_001"));
    }

    @ParameterizedTest(name = "q=[{0}] topK={1} threshold={2}")
    @CsvSource({
            "'   ', 4, 0.0",
            "트랜잭션, 99, 0.0",
            "트랜잭션, 0, 0.0",
            "트랜잭션, 4, 1.5"
    })
    @DisplayName("문서 검색 값이 범위를 벗어나면 검색하지 않고 400을 준다")
    void rejectsInvalidSearchParameters(String q, String topK, String threshold) throws Exception {
        search(q, topK, threshold)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));

        verifyNoInteractions(documentSearchService);
    }

    @Test
    @DisplayName("문서 검색 값이 맞으면 200을 준다")
    void searchesDocuments() throws Exception {
        when(documentSearchService.search("트랜잭션", 4, 0.0, null))
                .thenReturn(new DocumentSearchResponseData(List.of()));

        search("트랜잭션", "4", "0.0")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.results").isArray());
    }

    private ResultActions search(String q, String topK, String threshold) throws Exception {
        return mvc.perform(get("/api/ai/documents/search")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenProvider.createAccessToken(EMAIL))
                .param("q", q)
                .param("topK", topK)
                .param("threshold", threshold));
    }

    private ResultActions ask(String json) throws Exception {
        return mvc.perform(post("/api/ai/chat")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenProvider.createAccessToken(EMAIL))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }
}
