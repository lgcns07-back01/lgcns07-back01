package com.inspirecamp7.techblog.ai.chat;

import com.inspirecamp7.techblog.ai.chat.dto.ChatResponseData;
import com.inspirecamp7.techblog.ai.chat.dto.ChatResponseData.DocumentSourceDto;
import com.inspirecamp7.techblog.ai.chat.dto.ChatResponseData.DraftPostDto;
import com.inspirecamp7.techblog.ai.rag.ingest.IngestionService;
import com.inspirecamp7.techblog.ai.rag.search.SpringDocRetriever;
import com.inspirecamp7.techblog.ai.tool.PostAiTools;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

@Service
public class ChatService {

    private static final String NOT_FOUND_ANSWER = "제공된 문서에서 확인할 수 없습니다.";

    private final ChatClient blogChatClient;
    private final SpringDocRetriever docRetriever;
    private final PostAiTools postAiTools;

    public record AiDraftPayload(
            String answer,
            Long postId,
            String draftTitle,
            String draftContent
    ) {}

    public ChatService(ChatClient blogChatClient, SpringDocRetriever docRetriever, PostAiTools postAiTools) {
        this.blogChatClient = blogChatClient;
        this.docRetriever = docRetriever;
        this.postAiTools = postAiTools;
    }

    public ChatResponseData chat(String question, String conversationId) {
        // 1) 질문을 영어로 바꿔 관련 문서 조각을 찾는다
        List<Document> docs = docRetriever.retrieve(question);

        // 2) 찾은 문서와 원래 질문을 함께 AI 에게 준다
        AiDraftPayload payload = blogChatClient.prompt()
                .user(withDocuments(question, docs))
                .tools(postAiTools)
                .call()
                .entity(AiDraftPayload.class);

        if (payload == null) {
            return new ChatResponseData(NOT_FOUND_ANSWER, List.of(), null);
        }

        DraftPostDto draft = null;
        if (payload.draftTitle() != null && !payload.draftTitle().isBlank()
                && payload.draftContent() != null && !payload.draftContent().isBlank()) {
            draft = new DraftPostDto(payload.postId(), payload.draftTitle(), payload.draftContent());
        }

        String answer = (payload.answer() != null && !payload.answer().isBlank())
                ? payload.answer()
                : NOT_FOUND_ANSWER;

        // 3) 모른다고 답했으면 출처를 붙이지 않는다
        List<DocumentSourceDto> sources = answer.contains(NOT_FOUND_ANSWER) ? List.of() : toSources(docs);

        return new ChatResponseData(answer, sources, draft);
    }

    // AI 에게 보낼 글 : [참고 문서] 조각들 + [질문] 원래 한국어 질문
    private String withDocuments(String question, List<Document> docs) {
        String context = docs.isEmpty()
                ? "(찾은 문서 없음)"
                : docs.stream().map(Document::getText).collect(Collectors.joining("\n---\n"));
        return "[참고 문서]\n" + context + "\n\n[질문]\n" + question;
    }

    // 조각마다 붙어 있는 이름표에서 출처를 꺼낸다. 같은 문서에서 나온 조각은 한 번만 보여 준다
    private List<DocumentSourceDto> toSources(List<Document> docs) {
        return docs.stream()
                .map(Document::getMetadata)
                .map(meta -> new DocumentSourceDto(
                        String.valueOf(meta.get(IngestionService.SOURCE_KEY)),
                        String.valueOf(meta.get(IngestionService.TECH_KEY)),
                        String.valueOf(meta.get(IngestionService.VERSION_KEY))))
                .distinct()
                .toList();
    }
}