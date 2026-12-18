package com.inspirecamp7.techblog.ai.chat;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.stereotype.Component;

import com.inspirecamp7.techblog.ai.tool.ChatToolRecord;
import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse.EditPreview;

/**
 * AI 가 만든 초안에 임시저장용 번호를 붙일지 정한다.
 * 새 글이면 새 번호를, 이번 질문에서 수정용으로 연 내 글이면 보관함의 번호를 붙인다.
 * 번호가 안 맞으면 초안을 주지 않는다. 임시저장할 때 남의 글이나 엉뚱한 글을 덮어쓰지 못하게 하려는 것이다.
 */
@Component
public class ChatDraftBuilder {

    // 초안을 줄 때 답 끝에 붙이는 안내. 지시문으로 시켰더니 AI 가 안내하지 않아서 서버가 붙인다
    public static final String DRAFT_GUIDE =
            "초안은 아직 저장되지 않았습니다. 화면에서 확인한 뒤 저장하거나, 바로 올리지 않으려면 임시저장할 수 있습니다.";

    // 고친다는 글을 이번 질문에서 열지 않았을 때 하는 안내
    public static final String CHECK_TARGET =
            "어느 글을 고칠지 확인하지 못해 초안을 만들지 않았습니다. 글 번호와 함께 다시 고쳐 달라고 말씀해 주세요.";

    private final Supplier<UUID> newRequestId;

    public ChatDraftBuilder() {
        this(UUID::randomUUID);
    }

    // 테스트에서 번호를 정해 넣을 때 쓴다
    ChatDraftBuilder(Supplier<UUID> newRequestId) {
        this.newRequestId = newRequestId;
    }

    /** 화면에 보낼 초안. 저장할 때 화면이 그대로 돌려보낸다 */
    public record LinkedDraft(
            UUID requestId,
            Long postId,
            LocalDateTime basePostUpdatedAt,
            String title,
            String content
    ) {}

    /** 초안(없을 수도 있음)과 답 끝에 붙일 안내(없을 수도 있음) */
    public record Outcome(LinkedDraft draft, String notice) {

        static final Outcome NONE = new Outcome(null, null);

        // 안내를 답 끝에 붙인다. 이미 같은 말이 있거나 임시저장을 안내했으면 다시 붙이지 않는다
        public String appendTo(String answer) {
            if (notice == null || answer == null || answer.contains(notice)
                    || (notice.equals(DRAFT_GUIDE) && answer.contains("임시저장"))) {
                return answer;
            }
            return answer + "\n\n" + notice;
        }
    }

    /**
     * @param userId  로그인한 사용자 번호(서버가 꺼낸 값. AI 가 준 값이 아니다)
     * @param postId  AI 가 고친다고 한 글 번호. 새 글이면 null
     * @param record  이번 질문의 보관함
     */
    public Outcome build(Long userId, Long postId, String title, String content, ChatToolRecord record) {
        // 제목이나 본문이 없으면 초안이 아니다. 일반 답변이다
        if (isBlank(title) || isBlank(content)) {
            return Outcome.NONE;
        }
        // 읽은 글을 그대로 옮긴 것이면 고친 게 없다. "1번 글 확인해 줘"에 초안 열기 버튼이 뜨지 않게 한다
        if (record.isUnchangedCopy(title, content)) {
            return Outcome.NONE;
        }
        // 새 글: 초안마다 새 번호. 원문이 없으니 원문 시각도 없다
        if (postId == null) {
            return new Outcome(new LinkedDraft(newRequestId.get(), null, null, title, content), DRAFT_GUIDE);
        }
        // 수정: 이번 질문에서 수정용으로 연 내 글일 때만 그 번호표를 붙인다
        Optional<EditPreview> preview = record.findEdit(userId, postId);
        if (preview.isEmpty()) {
            return new Outcome(null, CHECK_TARGET);
        }
        EditPreview opened = preview.get();
        LinkedDraft draft = new LinkedDraft(opened.requestId(), opened.originalPostId(),
                opened.basePostUpdatedAt(), title, content);
        return new Outcome(draft, DRAFT_GUIDE);
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
