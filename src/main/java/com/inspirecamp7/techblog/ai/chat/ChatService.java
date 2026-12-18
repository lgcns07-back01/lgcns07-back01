package com.inspirecamp7.techblog.ai.chat;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.inspirecamp7.techblog.ai.chat.dto.ChatResponseData;
import com.inspirecamp7.techblog.ai.chat.dto.ChatResponseData.DocumentSourceDto;
import com.inspirecamp7.techblog.ai.chat.dto.ChatResponseData.DraftPostDto;
import com.inspirecamp7.techblog.ai.chat.dto.EditorSnapshot;
import com.inspirecamp7.techblog.ai.exception.AiErrorCode;
import com.inspirecamp7.techblog.ai.rag.ingest.IngestionService;
import com.inspirecamp7.techblog.ai.rag.search.SpringDocRetriever;
import com.inspirecamp7.techblog.ai.tool.ChatToolRecord;
import com.inspirecamp7.techblog.ai.tool.PostAiTools;
import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse.EditPreview;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.security.details.CustomUserDetails;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.document.Document;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.Authentication;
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
    private final ChatDraftBuilder draftBuilder;

    // 대화마다 바로 앞에 수정안을 준 글 번호. "더 짧게 해 줘"가 어느 글인지 알 때 쓴다. 대화 기억처럼 서버를 끄면 사라진다
    private final Map<String, Long> lastEdited = new ConcurrentHashMap<>();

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
                       ChatMemory chatMemory, ChatDraftBuilder draftBuilder) {
        this.blogChatClient = blogChatClient;
        this.docRetriever = docRetriever;
        this.postAiTools = postAiTools;
        this.chatMemory = chatMemory;
        this.draftBuilder = draftBuilder;
    }

    // AI 호출이 실패하면 502(AI_001)로 바꾼다. DB 오류는 그대로 두어 500이 되게 한다
    public ChatResponseData chat(String question, String conversationId) {
        return chat(question, conversationId, null);
    }

    // editor : 글쓰기 화면에 지금 쓰여 있는 글. 챗봇 질문이면 null
    public ChatResponseData chat(String question, String conversationId, EditorSnapshot editor) {
        try {
            return answer(question, memoryKey(conversationId), editor);
        } catch (DataAccessException | BusinessException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("AI 답변 생성에 실패했습니다.", e);
            throw new BusinessException(AiErrorCode.AI_RESPONSE_FAILED);
        }
    }

    private ChatResponseData answer(String question, String memoryKey, EditorSnapshot editor) {
        List<String> previousQuestions = previousQuestions(memoryKey);
        EditRequest edit = editor != null
                ? EditRequest.forEditor(question)
                : EditRequest.of(question, memoryKey == null ? null : lastEdited.get(memoryKey));

        // 이전 대화가 없는데 "그거"라고 하면 AI 가 엉뚱한 문서로 추측한다. AI 를 부르지 않고 되묻는다
        if (editor == null && edit.target() == null && previousQuestions.isEmpty() && REFERS_TO_PREVIOUS.matcher(question).find()) {
            return new ChatResponseData(ASK_WHAT_ANSWER, List.of(), null);
        }

        // 이번 질문에서 읽은 글을 담는 보관함. 질문이 끝나면 버린다
        ChatToolRecord record = new ChatToolRecord();

        // 고칠 글이 정해졌으면 AI 를 부르기 전에 서버가 원문을 연다. 남의 글이나 없는 글이면 여기서 끝낸다
        String original = null;
        if (edit.target() != null) {
            original = postAiTools.getMyPostForEdit(edit.target(), new ToolContext(record.toToolContext()));
            if (record.refusal().isPresent()) {
                return new ChatResponseData(record.refusal().get(), List.of(), null);
            }
        }

        // 1) 질문을 영어로 바꿔 관련 문서 조각을 찾는다. "그거 예제 보여줘"도 찾도록 이전 질문을 함께 본다
        List<Document> docs = docRetriever.retrieve(searchText(withTopic(question, editor), previousQuestions));

        // 2) 찾은 문서와 원래 질문을 함께 AI 에게 준다
        // 대화 기억에는 마지막 사용자 메시지(질문)와 답만 저장된다. 문서는 따로 보내야 기억에 쌓이지 않는다
        ChatClient.ChatClientRequestSpec request = blogChatClient.prompt()
                .messages(contextMessages(docs, original, edit.followUp(), editor))
                .user(question)
                .tools(postAiTools);

        request = request.toolContext(record.toToolContext());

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

        // 초안을 줄지, 어떤 번호를 붙일지는 ChatDraftBuilder 가 정한다
        Long userId = currentUserId();
        ChatDraftBuilder.Outcome outcome = buildDraft(payload, edit, userId, record, editor);
        rememberEdited(memoryKey, edit, outcome.draft());

        // 초안을 뺐는데 AI 의 "수정안을 만들었습니다"나 참고 문서가 남지 않도록 답 전체를 안내로 바꾼다
        if (outcome.replace()) {
            return new ChatResponseData(outcome.notice(), List.of(), null);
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

        return new ChatResponseData(outcome.appendTo(answer), sources, toDraftDto(outcome.draft(), userId, record));
    }

    private ChatDraftBuilder.Outcome buildDraft(AiDraftPayload payload, EditRequest edit, Long userId,
                                                ChatToolRecord record, EditorSnapshot editor) {
        String title = payload.draftTitle();
        String content = payload.draftContent();
        // "내용만", "제목만" 바꿔 달라고 했으면 나머지 칸은 원문을 쓴다
        EditPreview preview = record.findEdit(userId, edit.target()).orElse(null);
        if (preview != null) {
            title = edit.keepTitle() ? preview.title() : title;
            content = edit.keepContent() ? preview.content() : content;
        }
        // 글쓰기 화면이면 화면에 있던 글이 원문이다. 비어 있던 칸은 AI 가 쓴 것을 준다
        if (editor != null) {
            title = edit.keepTitle() && StringUtils.hasText(editor.title()) ? editor.title() : title;
            content = edit.keepContent() && StringUtils.hasText(editor.content()) ? editor.content() : content;
        }
        // 고칠 글을 서버가 정했으면 AI 가 번호를 빼먹거나 잘못 적어도 그 글로 본다
        Long postId = edit.target() != null ? edit.target() : payload.postId();

        boolean hasDraft = StringUtils.hasText(title) && StringUtils.hasText(content);
        if (hasDraft && !edit.newPost() && !edit.allows(postId)) {
            return ChatDraftBuilder.Outcome.refuse(ChatDraftBuilder.CHECK_TARGET);
        }
        return draftBuilder.build(userId, postId, title, content, record, edit.newPost());
    }

    // 다음 질문이 "더 짧게 해 줘"일 때 쓸 글 번호를 적는다. 그사이 다른 이야기를 했으면 지운다
    private void rememberEdited(String memoryKey, EditRequest edit, ChatDraftBuilder.LinkedDraft draft) {
        if (memoryKey == null) {
            return;
        }
        if (draft != null && draft.postId() != null) {
            lastEdited.put(memoryKey, draft.postId());
        } else if (draft != null || edit.target() == null) {
            lastEdited.remove(memoryKey);
        }
    }

    // 질문 앞에 함께 보낼 글 : 참고 문서, 그리고 고칠 글의 원문
    private Message[] contextMessages(List<Document> docs, String original, boolean followUp,
                                      EditorSnapshot editor) {
        List<Message> messages = new ArrayList<>();
        messages.add(new UserMessage(documentsText(docs)));
        if (original != null) {
            messages.add(new UserMessage("[고칠 글의 원문] 이미 조회했으므로 Tool을 다시 부르지 않는다. "
                    + (followUp ? "이전 대화에서 만든 초안이 있으면 그 초안을 이어서 고친다.\n" : "\n") + original));
        }
        if (editor != null) {
            messages.add(new UserMessage("""
                    [편집 중인 글] 사용자가 글쓰기 화면에서 쓰고 있는 글이다. Tool로 저장된 글을 찾지 말고 이 글만 쓴다.
                    작성이나 수정을 부탁하면 draftTitle과 draftContent에 글 전체를 넣고 postId는 null로 둔다.
                    부탁하지 않은 부분은 줄이거나 빼지 말고 그대로 옮긴다. 질문이나 요약만 부탁하면 answer로만 답한다.
                    제목: %s
                    본문:
                    %s""".formatted(editor.title(), editor.content())));
        }
        return messages.toArray(Message[]::new);
    }

    // "더 쉽게 고쳐 줘"만으로는 찾을 문서를 알 수 없어서 편집 중인 글의 제목을 함께 본다
    private String withTopic(String question, EditorSnapshot editor) {
        return editor == null || !StringUtils.hasText(editor.title()) ? question : editor.title() + " : " + question;
    }

    // 화면에 보낼 초안. 수정안이면 원문을 읽을 때 받은 기록을 함께 보낸다
    private DraftPostDto toDraftDto(ChatDraftBuilder.LinkedDraft draft, Long userId, ChatToolRecord record) {
        if (draft == null) {
            return null;
        }
        EditPreview preview = record.findEdit(userId, draft.postId()).orElse(null);
        return new DraftPostDto(draft.postId(), draft.title(), draft.content(), draft.requestId(),
                draft.basePostUpdatedAt(),
                preview == null ? null : preview.postVersion(),
                preview == null ? null : preview.categoryId(),
                preview == null ? null : preview.expiresAt());
    }

    // 서버가 JWT 로 확인한 로그인 사용자 번호
    private Long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof CustomUserDetails user
                ? user.getId() : null;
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