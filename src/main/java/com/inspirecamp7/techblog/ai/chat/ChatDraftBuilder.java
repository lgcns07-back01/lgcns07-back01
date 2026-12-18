package com.inspirecamp7.techblog.ai.chat;

import java.time.Clock;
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

    // 원문을 연 지 30분이 지나 번호표가 만료됐을 때
    public static final String EXPIRED =
            "원문을 연 지 30분이 지나 초안을 만들지 않았습니다. 다시 고쳐 달라고 말씀해 주세요.";

    // 제목이 게시글 제목 칸(255자)보다 길 때
    public static final String TITLE_TOO_LONG =
            "제목이 255자를 넘어 초안을 만들지 않았습니다. 제목을 줄여 다시 요청해 주세요.";

    // 고쳐 달라고 했는데 원문과 달라진 것이 없을 때
    public static final String UNCHANGED =
            "원문과 달라진 내용이 없어 초안을 만들지 않았습니다. 바꿀 내용을 구체적으로 말씀해 주세요.";

    private static final int TITLE_MAX = 255;

    private final Supplier<UUID> newRequestId;
    private final Clock clock;

    public ChatDraftBuilder() {
        this(UUID::randomUUID, Clock.systemUTC());
    }

    // 테스트에서 번호를 정해 넣을 때 쓴다
    ChatDraftBuilder(Supplier<UUID> newRequestId) {
        this(newRequestId, Clock.systemUTC());
    }

    // 테스트에서 지금 시각을 정해 넣을 때 쓴다(만료 확인)
    ChatDraftBuilder(Supplier<UUID> newRequestId, Clock clock) {
        this.newRequestId = newRequestId;
        this.clock = clock;
    }

    /** 화면에 보낼 초안. 저장할 때 화면이 그대로 돌려보낸다 */
    public record LinkedDraft(
            UUID requestId,
            Long postId,
            LocalDateTime basePostUpdatedAt,
            String title,
            String content
    ) {}

    /**
     * 초안(없을 수도 있음)과 안내(없을 수도 있음).
     * replace 가 true 면 AI 의 답 대신 안내만 보여 준다. 초안을 뺐는데 "초안을 만들었습니다"가 남지 않게 하려는 것이다
     */
    public record Outcome(LinkedDraft draft, String notice, boolean replace) {

        static final Outcome NONE = new Outcome(null, null, false);

        public Outcome(LinkedDraft draft, String notice) {
            this(draft, notice, false);
        }

        static Outcome refuse(String notice) {
            return new Outcome(null, notice, true);
        }

        // 안내를 답 끝에 붙인다. 이미 같은 말이 있거나 임시저장을 안내했으면 다시 붙이지 않는다
        public String appendTo(String answer) {
            if (replace && notice != null) {
                return notice;
            }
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
        return build(userId, postId, title, content, record, false);
    }

    /** @param newPost 새 글을 써 달라는 질문이면 true. AI 가 글 번호를 넣었어도 새 글로 만든다 */
    public Outcome build(Long userId, Long postId, String title, String content, ChatToolRecord record,
                         boolean newPost) {
        // 제목이나 본문이 없으면 초안이 아니다. 일반 답변이다
        if (isBlank(title) || isBlank(content)) {
            return Outcome.NONE;
        }
        // 이번 질문에서 수정을 거절했으면(남의 글, 없는 글) 새 글 초안으로 바꿔 쓴 것도 주지 않는다
        Optional<String> refusal = record.refusal();
        if (refusal.isPresent() && !newPost) {
            return Outcome.refuse(refusal.get());
        }
        Optional<EditPreview> preview = newPost ? Optional.empty() : record.findEdit(userId, postId);
        if (preview.isPresent()) {
            // 고쳐 달라고 했는데 그 글의 원문과 똑같으면 왜 초안이 없는지 알려 준다
            if (ChatToolRecord.isUnchanged(preview.get(), title, content)) {
                return Outcome.refuse(UNCHANGED);
            }
        } else if (record.isUnchangedCopy(title, content)) {
            // 읽은 글을 그대로 옮긴 것이면 조용히 뺀다("1번 글 확인해 줘")
            return Outcome.NONE;
        }
        // 제목이 게시글 제목 칸보다 길면 저장할 수 없다
        if (title.length() > TITLE_MAX) {
            return Outcome.refuse(TITLE_TOO_LONG);
        }
        // 새 글: 초안마다 새 번호. 원문이 없으니 원문 시각도 없다
        if (newPost || postId == null) {
            // 수정용으로 글을 열고도 번호를 빼먹었으면 새 글로 만들지 않고 다시 묻는다
            if (!newPost && record.hasEdit()) {
                return Outcome.refuse(CHECK_TARGET);
            }
            return new Outcome(new LinkedDraft(newRequestId.get(), null, null, title, content), DRAFT_GUIDE);
        }
        // 수정: 이번 질문에서 수정용으로 연 내 글일 때만 그 번호표를 붙인다
        if (preview.isEmpty()) {
            return Outcome.refuse(CHECK_TARGET);
        }
        EditPreview opened = preview.get();
        // AI 가 답하는 사이 번호표가 만료됐으면 저장할 수 없다
        if (opened.expiresAt() != null && !clock.instant().isBefore(opened.expiresAt())) {
            // 저장은 막지만 AI 가 쓴 글은 잃어버리지 않게 보여 준다
            return Outcome.refuse(EXPIRED + "\n\n---\n\n**" + title + "**\n\n" + content);
        }
        LinkedDraft draft = new LinkedDraft(opened.requestId(), opened.originalPostId(),
                opened.basePostUpdatedAt(), title, content);
        return new Outcome(draft, DRAFT_GUIDE);
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
