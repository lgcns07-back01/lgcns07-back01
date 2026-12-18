package com.inspirecamp7.techblog.ai.tool;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import org.springframework.ai.chat.model.ToolContext;

import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse.EditPreview;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.global.exception.BusinessException;

/**
 * 질문 하나를 처리하는 동안만 쓰는 보관함.
 * 이번 질문에서 도구가 수정용으로 연 글(번호표)과 읽기만 한 글을 적어 두고, 질문이 끝나면 버린다.
 * 싱글턴 필드나 대화 기억에 두지 않아서 다른 질문, 다른 사람의 기록과 섞이지 않는다.
 */
public class ChatToolRecord {

    // ChatService 가 toolContext 에 넣고, 도구가 꺼낼 때 쓰는 이름
    public static final String KEY = "chatToolRecord";

    private final Map<String, EditPreview> editPreviews = new ConcurrentHashMap<>();
    private final Map<Long, ReadPost> readPosts = new ConcurrentHashMap<>();
    // 이번 질문에서 수정을 거절한 글과 그 이유. 거절한 뒤 AI 가 새 글 초안으로 바꿔 쓰는 것을 막는 데 쓴다
    private final Map<Long, String> refusals = new ConcurrentHashMap<>();

    public static final String NOT_MY_POST = "본인이 작성한 게시글만 수정할 수 있습니다. 이 글은 수정 권한이 없어 초안을 만들지 않았습니다.";

    private record ReadPost(String title, String content) {
    }

    // ChatService 에서 .toolContext(record.toToolContext()) 로 넘긴다
    public Map<String, Object> toToolContext() {
        return Map.of(KEY, this);
    }

    // 도구에서 꺼낸다. 보관함 없이 불린 경우(테스트 등)에는 빈 보관함을 줘서 아무것도 연결되지 않게 한다
    public static ChatToolRecord from(ToolContext toolContext) {
        if (toolContext != null && toolContext.getContext().get(KEY) instanceof ChatToolRecord record) {
            return record;
        }
        return new ChatToolRecord();
    }

    /**
     * 수정할 글의 번호표를 받는다.
     * 같은 질문에서 같은 글을 다시 열면 처음 받은 번호표를 그대로 돌려준다.
     * 처음이면 opener 로 새로 받는다. opener 가 오류를 내면 번호표는 적지 않는다.
     * 남의 글이거나 없는 글이라 거절되면 그 이유를 적어 두고, 오류는 그대로 다시 던진다.
     */
    public EditPreview openEdit(Long userId, Long postId, Supplier<EditPreview> opener) {
        String key = key(userId, postId);
        EditPreview found = editPreviews.get(key);
        if (found != null) {
            return found;
        }
        EditPreview opened;
        try {
            opened = opener.get();
        } catch (BusinessException e) {
            if (postId != null && e.getErrorCode() == DraftErrorCode.DRAFT_INVALID_ORIGINAL_POST) {
                refusals.putIfAbsent(postId, NOT_MY_POST);
            } else if (postId != null && e.getErrorCode() == PostErrorCode.NOT_FOUND) {
                refusals.putIfAbsent(postId, postId + "번 게시글을 찾을 수 없어 초안을 만들지 않았습니다.");
            }
            throw e;
        }
        EditPreview before = editPreviews.putIfAbsent(key, opened);
        return before != null ? before : opened;
    }

    // 이번 질문에서 수정을 거절한 적이 있으면 그 이유를 준다. 없으면 빈 값
    public Optional<String> refusal() {
        return refusals.values().stream().findFirst();
    }

    // 이번 질문에서 수정용으로 연 글이면 그 번호표를 준다. 안 열었으면 빈 값
    public Optional<EditPreview> findEdit(Long userId, Long postId) {
        if (userId == null || postId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(editPreviews.get(key(userId, postId)));
    }

    // 이번 질문에서 수정용으로 연 글이 하나라도 있는지
    public boolean hasEdit() {
        return !editPreviews.isEmpty();
    }

    // 고친다는 그 글의 원문과 똑같은지. 다른 글과 같아진 것은 고친 것으로 본다
    public static boolean isUnchanged(EditPreview original, String title, String content) {
        return same(original.title(), title) && same(original.content(), content);
    }

    // 읽기만 한 글을 적어 둔다. 그 글을 그대로 옮긴 초안을 걸러 낼 때 쓴다
    public void rememberRead(Long postId, String title, String content) {
        if (postId != null) {
            readPosts.put(postId, new ReadPost(title, content));
        }
    }

    /**
     * 이번 질문에서 읽은 글을 고치지 않고 그대로 옮긴 초안인지 본다.
     * "1번 글 확인해 줘"에 원문이 초안으로 오면 화면에 초안 열기 버튼이 떠서, 이런 초안은 보여 주지 않는다.
     */
    public boolean isUnchangedCopy(String title, String content) {
        boolean sameAsRead = readPosts.values().stream()
                .anyMatch(post -> same(post.title(), title) && same(post.content(), content));
        boolean sameAsEdit = editPreviews.values().stream()
                .anyMatch(preview -> same(preview.title(), title) && same(preview.content(), content));
        return sameAsRead || sameAsEdit;
    }

    private static String key(Long userId, Long postId) {
        return userId + ":" + postId;
    }

    // 앞뒤 공백과 줄바꿈 모양만 다른 것은 같은 글로 본다
    private static boolean same(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return normalize(a).equals(normalize(b));
    }

    private static String normalize(String text) {
        return text.replace("\r\n", "\n").strip();
    }
}
