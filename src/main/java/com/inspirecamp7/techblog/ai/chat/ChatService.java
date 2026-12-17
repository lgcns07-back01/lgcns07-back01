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
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.document.Document;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private static final String NOT_FOUND_ANSWER = "제공된 문서에서 확인할 수 없습니다.";

    private static final String ASK_WHAT_ANSWER = "어떤 내용을 말씀하시는지 조금 더 자세히 알려 주세요.";

    // "그거 예제 보여줘", "방금 답변 줄여줘"처럼 앞의 내용을 가리키며 시작하는 질문
    private static final Pattern REFERS_TO_PREVIOUS = Pattern.compile(
            "^(그거|그것|그건|그걸|그게|이거|이것|이건|이걸|(그|방금|아까|위) ?(글|코드|내용|답변|초안|예제))");

    private static final int SEARCH_HISTORY_SIZE = 2;   // 문서를 찾을 때 함께 볼 이전 질문 수

    private final ChatClient blogChatClient;
    private final SpringDocRetriever docRetriever;
    private final PostAiTools postAiTools;
    private final ChatMemory chatMemory;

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

    public ChatService(ChatClient blogChatClient, SpringDocRetriever docRetriever, PostAiTools postAiTools,
                       ChatMemory chatMemory) {
        this.blogChatClient = blogChatClient;
        this.docRetriever = docRetriever;
        this.postAiTools = postAiTools;
        this.chatMemory = chatMemory;
    }

    // AI 호출이 실패하면 502(AI_001)로 바꾼다. DB 오류는 그대로 두어 500이 되게 한다
    public ChatResponseData chat(String question, String conversationId) {
        try {
            return answer(question, memoryKey(conversationId));
        } catch (DataAccessException | BusinessException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("AI 답변 생성에 실패했습니다.", e);
            throw new BusinessException(AiErrorCode.AI_RESPONSE_FAILED);
        }
    }

    private ChatResponseData answer(String question, String memoryKey) {
        List<String> previousQuestions = previousQuestions(memoryKey);

        // 이전 대화가 없는데 "그거"라고 하면 AI 가 엉뚱한 문서로 추측한다. AI 를 부르지 않고 되묻는다
        if (previousQuestions.isEmpty() && REFERS_TO_PREVIOUS.matcher(question).find()) {
            return new ChatResponseData(ASK_WHAT_ANSWER, List.of(), null);
        }

        // 1) 질문을 영어로 바꿔 관련 문서 조각을 찾는다. "그거 예제 보여줘"도 찾도록 이전 질문을 함께 본다
        List<Document> docs = docRetriever.retrieve(searchText(question, previousQuestions));

        // 2) 찾은 문서와 원래 질문을 함께 AI 에게 준다
        // 대화 기억에는 마지막 사용자 메시지(질문)와 답만 저장된다. 문서는 따로 보내야 기억에 쌓이지 않는다
        ChatClient.ChatClientRequestSpec request = blogChatClient.prompt()
                .messages(new UserMessage(documentsText(docs)))
                .user(question)
                .tools(postAiTools);

        if (memoryKey != null) {
            request = request.advisors(advisor -> advisor
                    .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                    .param(ChatMemory.CONVERSATION_ID, memoryKey));
        }

        AiDraftPayload payload = request.call()
                .entity(AiDraftPayload.class);

        if (payload == null) {
            throw new BusinessException(AiErrorCode.AI_RESPONSE_FAILED);
        }

        DraftPostDto draft = null;
        if (payload.draftTitle() != null && !payload.draftTitle().isBlank()
                && payload.draftContent() != null && !payload.draftContent().isBlank()) {
            // TODO 수정안은 이번 요청의 getMyPostForEdit 기록과 postId가 일치할 때만 서버의 기준 시각을 연결한다.
            // TODO 미리보기 저장 시 Draft에서 대조할 수 있도록 사용자와 requestId별로 검증된 원문 정보를 보관한다.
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

        // TODO 작성 후 임시저장 모드에서만 DraftService.create를 호출하고 재시도에는 같은 requestId를 사용한다.
        // TODO DTO 검증이나 저장이 실패하면 생성 결과와 미저장 상태를 함께 반환한다.
        return new ChatResponseData(answer, sources, draft);
    }

    // AI 가 코드 상자 표시(```)까지 같이 보냈으면 그 줄을 지운다. 남겨 두면 상자가 중간에 닫힌다
    private String codeBlock(String code) {
        return "\n\n```java\n" + code.replaceAll("(?m)^\\s*```.*$", "").strip() + "\n```";
    }

    // 대화를 구분하는 열쇠 : 로그인한 사용자 이메일 + 대화 번호. 대화 번호가 같아도 남의 대화는 보이지 않는다
    // 대화 번호가 없으면 null (이전 대화를 기억하지 않는다)
    private String memoryKey(String conversationId) {
        if (!StringUtils.hasText(conversationId)) {
            return null;
        }
        return SecurityContextHolder.getContext().getAuthentication().getName() + ":" + conversationId;
    }

    // 이 대화에서 앞서 한 질문들. 기억하지 않는 대화면 빈 목록
    private List<String> previousQuestions(String memoryKey) {
        if (memoryKey == null) {
            return List.of();
        }
        return chatMemory.get(memoryKey).stream()
                .filter(UserMessage.class::isInstance)
                .map(Message::getText)
                .toList();
    }

    // 문서를 찾을 때 쓸 글 : 최근 이전 질문 + 지금 질문. 이전 질문이 없으면 지금 질문만
    private String searchText(String question, List<String> previous) {
        if (previous.isEmpty()) {
            return question;
        }
        List<String> recent = previous.subList(Math.max(0, previous.size() - SEARCH_HISTORY_SIZE), previous.size());
        return "[Previous questions]\n" + String.join("\n", recent) + "\n\n[Current question]\n" + question;
    }

    // AI 에게 질문과 함께 보낼 [참고 문서] 조각들
    private String documentsText(List<Document> docs) {
        String context = docs.isEmpty()
                ? "(찾은 문서 없음)"
                : docs.stream().map(Document::getText).collect(Collectors.joining("\n---\n"));
        return "[참고 문서]\n" + context;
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