package com.inspirecamp7.techblog.ai.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.inspirecamp7.techblog.ai.rag.search.SpringDocRetriever;
import com.inspirecamp7.techblog.ai.tool.PostAiTools;
import com.inspirecamp7.techblog.domain.draft.service.DraftPreviewService;
import com.inspirecamp7.techblog.domain.post.service.PostService;

// 이전 대화를 기억하는지 확인한다. 가짜 AI 모델이 받은 메시지를 들여다보므로 OpenAI 를 부르지 않는다
class ChatMemoryTest {

    private static final String FIRST = "비밀번호는 어떻게 저장해?";
    private static final String SECOND = "그거 예제 보여줘";
    private static final String OTHER = "트랜잭션은 언제 롤백돼?";

    private final FakeChatModel model = new FakeChatModel();
    private final ChatMemory chatMemory = MessageWindowChatMemory.builder().maxMessages(10).build();
    private final SpringDocRetriever docRetriever = mock(SpringDocRetriever.class);
    private final ChatService chatService = new ChatService(ChatClient.create(model), docRetriever,
            new PostAiTools(mock(PostService.class), mock(DraftPreviewService.class)), chatMemory, new ChatDraftBuilder());

    @BeforeEach
    void setUp() {
        when(docRetriever.retrieve(anyString())).thenReturn(List.of(new Document("문서조각")));
        login("a@example.org");
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("같은 대화면 이전 질문과 답을 함께 보낸다")
    void sendsPreviousTurnInSameConversation() {
        chatService.chat(FIRST, "chat-1");
        chatService.chat(SECOND, "chat-1");

        assertThat(model.lastPrompt()).contains(FIRST, "가짜 답변", SECOND);
    }

    @Test
    @DisplayName("대화 번호가 다르거나 없으면 이전 대화를 보내지 않는다")
    void doesNotMixConversations() {
        chatService.chat(FIRST, "chat-1");

        chatService.chat(OTHER, "chat-2");
        assertThat(model.lastPrompt()).doesNotContain(FIRST);

        chatService.chat(OTHER, null);
        assertThat(model.lastPrompt()).contains(OTHER).doesNotContain(FIRST);
    }

    @Test
    @DisplayName("대화 번호가 같아도 다른 사용자의 대화는 보내지 않는다")
    void doesNotMixUsers() {
        chatService.chat(FIRST, "chat-1");

        login("b@example.org");
        chatService.chat(OTHER, "chat-1");

        assertThat(model.lastPrompt()).contains(OTHER).doesNotContain(FIRST);
    }

    @Test
    @DisplayName("참고 문서는 AI에게 보내지만 대화 기억에는 저장하지 않는다")
    void doesNotStoreDocuments() {
        chatService.chat(FIRST, "chat-1");

        assertThat(model.lastPrompt()).contains("문서조각");
        List<Message> stored = chatMemory.get("a@example.org:chat-1");
        assertThat(stored).hasSize(2);
        assertThat(stored.get(0).getText()).isEqualTo(FIRST);
        assertThat(stored.get(1).getText()).contains("가짜 답변");
    }

    @Test
    @DisplayName("이어지는 질문은 이전 질문까지 함께 써서 문서를 찾는다")
    void searchesWithPreviousQuestion() {
        chatService.chat(FIRST, "chat-1");
        chatService.chat(SECOND, "chat-1");

        ArgumentCaptor<String> search = ArgumentCaptor.forClass(String.class);
        verify(docRetriever, times(2)).retrieve(search.capture());
        assertThat(search.getAllValues().get(0)).isEqualTo(FIRST);
        assertThat(search.getAllValues().get(1)).contains(FIRST, SECOND);
    }

    @Test
    @DisplayName("이전 대화가 없는데 '그거'라고 물으면 AI를 부르지 않고 되묻는다")
    void asksBackWhenThereIsNothingToReferTo() {
        assertThat(chatService.chat(SECOND, "chat-1").answer()).contains("어떤 내용을 말씀하시는지");

        assertThat(model.prompts).isEmpty();
    }

    private void login(String email) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(email, null, List.of()));
    }

    // 받은 메시지를 모아 두고 항상 같은 답을 주는 가짜 AI
    private static class FakeChatModel implements ChatModel {

        private final List<String> prompts = new ArrayList<>();

        @Override
        public ChatResponse call(Prompt prompt) {
            prompts.add(prompt.getContents());
            return new ChatResponse(List.of(new Generation(
                    new AssistantMessage("{\"answer\":\"가짜 답변\",\"usedDocuments\":true}"))));
        }

        String lastPrompt() {
            return prompts.get(prompts.size() - 1);
        }
    }
}
