package com.inspirecamp7.techblog.ai.chat;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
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

    // AI 가 채울 칸. 칸마다 붙인 설명도 AI 에게 함께 간다
    // 코드를 넣을 칸이 없으면 AI 가 예제 코드를 초안 칸에 넣어서 화면에 나오지 않는다
    public record AiDraftPayload(
            @JsonPropertyDescription("사용자에게 보여 줄 답. 게시글 초안의 본문은 여기가 아니라 draftContent에 넣는다")
            String answer,
            @JsonPropertyDescription("예제 코드를 보여 달라고 했을 때 그 코드 전체. 설명 없이 코드만 넣고, 게시글 초안을 쓸 때나 보여 줄 코드가 없으면 null")
            String exampleCode,
            @JsonPropertyDescription("[참고 문서]의 내용을 답이나 예제 코드, 초안에 실제로 썼으면 true. 게시글 조회·요약이나 인사처럼 쓰지 않았으면 false")
            Boolean usedDocuments,
            @JsonPropertyDescription("기존 게시글을 고쳐 달라고 했을 때만 그 글 번호. 새 글이거나 글을 참고만 하면 null")
            Long postId,
            @JsonPropertyDescription("게시글 초안의 제목. 게시글을 써 달라거나 고쳐 달라고 하면 넣고, 그 밖에는 null")
            String draftTitle,
            @JsonPropertyDescription("게시글 초안의 본문 전체. 게시글을 써 달라거나 고쳐 달라고 하면 설명 글로 쓰고, 그 밖에는 null")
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

        String code = payload.exampleCode();
        boolean hasCode = code != null && !code.isBlank();

        // 설명이 비어 있어도 코드가 왔으면 모른다고 하지 않고 코드를 보여 준다
        String answer = payload.answer();
        if (answer == null || answer.isBlank()) {
            answer = hasCode ? "예제 코드입니다." : NOT_FOUND_ANSWER;
        }

        // 3) 참고 문서를 실제로 쓴 답변에만 출처를 붙인다. 모른다고 답했으면 붙이지 않는다
        boolean showSources = Boolean.TRUE.equals(payload.usedDocuments()) && !answer.contains(NOT_FOUND_ANSWER);
        List<DocumentSourceDto> sources = showSources ? toSources(docs) : List.of();

        // 4) 예제 코드가 있으면 답 아래에 코드 상자로 붙인다. 모른다고 답했으면 붙이지 않는다
        if (hasCode && !answer.contains(NOT_FOUND_ANSWER)) {
            answer += codeBlock(code);
        }

        return new ChatResponseData(answer, sources, draft);
    }

    // AI 가 코드 상자 표시(```)까지 같이 보냈으면 그 줄을 지운다. 남겨 두면 상자가 중간에 닫힌다
    private String codeBlock(String code) {
        return "\n\n```java\n" + code.replaceAll("(?m)^\\s*```.*$", "").strip() + "\n```";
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