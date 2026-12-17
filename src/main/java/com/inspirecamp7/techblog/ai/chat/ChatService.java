package com.inspirecamp7.techblog.ai.chat;

import com.inspirecamp7.techblog.ai.chat.dto.ChatResponseData;
import com.inspirecamp7.techblog.ai.chat.dto.ChatResponseData.DocumentSourceDto;
import com.inspirecamp7.techblog.ai.chat.dto.ChatResponseData.DraftPostDto;
import com.inspirecamp7.techblog.ai.exception.AiErrorCode;
import com.inspirecamp7.techblog.ai.rag.ingest.IngestionService;
import com.inspirecamp7.techblog.ai.rag.search.SpringDocRetriever;
import com.inspirecamp7.techblog.ai.tool.PostAiTools;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private static final String NOT_FOUND_ANSWER = "제공된 문서에서 확인할 수 없습니다.";

    private final ChatClient blogChatClient;
    private final SpringDocRetriever docRetriever;
    private final PostAiTools postAiTools;

    public record AiDraftPayload(
            String answer,
            Boolean usedDocuments,
            Long postId,
            String draftTitle,
            String draftContent
    ) {}

    public ChatService(ChatClient blogChatClient, SpringDocRetriever docRetriever, PostAiTools postAiTools) {
        this.blogChatClient = blogChatClient;
        this.docRetriever = docRetriever;
        this.postAiTools = postAiTools;
    }

    // AI 호출이 실패하면 502(AI_001)로 바꾼다. DB 오류는 그대로 두어 500이 되게 한다
    public ChatResponseData chat(String question, String conversationId) {
        try {
            return answer(question);
        } catch (DataAccessException | BusinessException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("AI 답변 생성에 실패했습니다.", e);
            throw new BusinessException(AiErrorCode.AI_RESPONSE_FAILED);
        }
    }

    private ChatResponseData answer(String question) {
        // 1) 질문을 영어로 바꿔 관련 문서 조각을 찾는다
        List<Document> docs = docRetriever.retrieve(question);

        // 2) 찾은 문서와 원래 질문을 함께 AI 에게 준다
        AiDraftPayload payload = blogChatClient.prompt()
                .user(withDocuments(question, docs))
                .tools(postAiTools)
                .call()
                .entity(AiDraftPayload.class);

        if (payload == null) {
            throw new BusinessException(AiErrorCode.AI_RESPONSE_FAILED);
        }

        DraftPostDto draft = null;
        if (payload.draftTitle() != null && !payload.draftTitle().isBlank()
                && payload.draftContent() != null && !payload.draftContent().isBlank()) {
            draft = new DraftPostDto(payload.postId(), payload.draftTitle(), payload.draftContent());
        }

        String answer = (payload.answer() != null && !payload.answer().isBlank())
                ? payload.answer()
                : NOT_FOUND_ANSWER;

        // 참고 문서를 실제로 쓴 답변에만 출처를 붙인다
        boolean showSources = Boolean.TRUE.equals(payload.usedDocuments()) && !answer.contains(NOT_FOUND_ANSWER);
        List<DocumentSourceDto> sources = showSources ? toSources(docs) : List.of();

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