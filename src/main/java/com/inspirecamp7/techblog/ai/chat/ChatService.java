package com.inspirecamp7.techblog.ai.chat;

import com.inspirecamp7.techblog.ai.chat.dto.ChatResponseData;
import com.inspirecamp7.techblog.ai.chat.dto.ChatResponseData.DraftPostDto;
import com.inspirecamp7.techblog.ai.tool.PostAiTools;
import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class ChatService {

    private final ChatClient blogChatClient;
    private final PostAiTools postAiTools;

    public record AiDraftPayload(
            String answer,
            Long postId,
            String draftTitle,
            String draftContent
    ) {}

    public ChatService(ChatClient blogChatClient, PostAiTools postAiTools) {
        this.blogChatClient = blogChatClient;
        this.postAiTools = postAiTools;
    }

    public ChatResponseData chat(String question, String conversationId) {
        AiDraftPayload payload = blogChatClient.prompt()
                .user(question)
                .tools(postAiTools)
                .call()
                .entity(AiDraftPayload.class);

        if (payload == null) {
            return new ChatResponseData("제공된 문서에서 확인할 수 없습니다.", List.of(), null);
        }

        DraftPostDto draft = null;
        if (payload.draftTitle() != null && !payload.draftTitle().isBlank()
                && payload.draftContent() != null && !payload.draftContent().isBlank()) {
            draft = new DraftPostDto(payload.postId(), payload.draftTitle(), payload.draftContent());
        }

        String answer = (payload.answer() != null && !payload.answer().isBlank())
                ? payload.answer()
                : "제공된 문서에서 확인할 수 없습니다.";

        return new ChatResponseData(answer, List.of(), draft);
    }
}