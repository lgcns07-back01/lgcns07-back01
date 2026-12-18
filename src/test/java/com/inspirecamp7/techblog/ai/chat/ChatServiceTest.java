package com.inspirecamp7.techblog.ai.chat;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.dao.DataAccessResourceFailureException;

import com.inspirecamp7.techblog.ai.exception.AiErrorCode;
import com.inspirecamp7.techblog.ai.rag.search.SpringDocRetriever;
import com.inspirecamp7.techblog.ai.tool.PostAiTools;
import com.inspirecamp7.techblog.global.exception.BusinessException;

// 오류 종류에 따라 ChatService 가 무엇을 던지는지 확인한다. OpenAI 와 DB 는 쓰지 않는다
class ChatServiceTest {

    private final ChatClient chatClient = mock(ChatClient.class);
    private final SpringDocRetriever docRetriever = mock(SpringDocRetriever.class);
    private final ChatService chatService = new ChatService(chatClient, docRetriever, mock(PostAiTools.class),
            mock(ChatMemory.class), new ChatDraftBuilder());

    @BeforeEach
    void setUp() {
        when(docRetriever.retrieve("질문")).thenReturn(List.of());
    }

    @Test
    @DisplayName("AI 호출이 실패하면 502 오류로 바꾼다")
    void convertsAiFailureToBadGateway() {
        when(chatClient.prompt()).thenThrow(new IllegalStateException("OpenAI 호출 실패"));

        assertThatThrownBy(() -> chatService.chat("질문", null))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", AiErrorCode.AI_RESPONSE_FAILED);
    }

    @Test
    @DisplayName("DB 오류는 AI 오류로 바꾸지 않고 그대로 던진다")
    void rethrowsDatabaseError() {
        DataAccessResourceFailureException dbError = new DataAccessResourceFailureException("DB 연결 실패");
        when(chatClient.prompt()).thenThrow(dbError);

        assertThatThrownBy(() -> chatService.chat("질문", null)).isSameAs(dbError);
    }
}
