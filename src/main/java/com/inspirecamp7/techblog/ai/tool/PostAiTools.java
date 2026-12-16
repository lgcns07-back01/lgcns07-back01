package com.inspirecamp7.techblog.ai.tool;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class PostAiTools {

    public record DummyPost(Long id, Long authorId, String title, String content) {}

    // 실제 JWT/서비스 연동 전 임시 테스트용 데이터 (나중에 PostService + SecurityContext로 교체)
    private static final Long MOCK_CURRENT_USER_ID = 1L;
    private static final Map<Long, DummyPost> DUMMY_POSTS = new ConcurrentHashMap<>();

    static {
        DUMMY_POSTS.put(1L, new DummyPost(1L, 1L, "Spring Boot 시작하기", "Spring Boot 자동 설정과 스타터 개요를 정리했습니다."));
        DUMMY_POSTS.put(2L, new DummyPost(2L, 1L, "JWT 필터 적용기", "OncePerRequestFilter로 JWT 토큰을 검증하는 흐름입니다."));
        DUMMY_POSTS.put(3L, new DummyPost(3L, 1L, "JPA 연관관계 메모", "1:N 연관관계와 지연 로딩 조회 시 주의점을 기록했습니다."));
        DUMMY_POSTS.put(5L, new DummyPost(5L, 2L, "타인 작성 글 예시", "다른 사용자(userId=2)가 작성한 게시글입니다."));
    }

    @Tool(description = "현재 로그인한 사용자가 작성한 게시글 목록을 조회합니다.")
    public String getMyPosts() {
        List<DummyPost> mine = DUMMY_POSTS.values().stream()
                .filter(p -> p.authorId().equals(MOCK_CURRENT_USER_ID))
                .toList();

        if (mine.isEmpty()) {
            return "작성한 게시글이 없습니다.";
        }

        StringBuilder sb = new StringBuilder("내 게시글 목록:\n");
        for (DummyPost post : mine) {
            sb.append("- [").append(post.id()).append("번] ")
              .append(post.title()).append(" : ").append(post.content()).append("\n");
        }
        return sb.toString();
    }

    @Tool(description = "게시글 번호(postId)로 특정 게시글의 제목, 본문, 작성자 ID를 조회합니다.")
    public String getPostDetail(Long postId) {
        DummyPost post = DUMMY_POSTS.get(postId);
        if (post == null) {
            return postId + "번 게시글을 찾을 수 없습니다.";
        }
        return String.format("[게시글 %d번] 제목: %s | 작성자ID: %d | 본문: %s",
                post.id(), post.title(), post.authorId(), post.content());
    }

    @Tool(description = "기존 게시글을 수정하기 전에 현재 로그인한 사용자가 해당 글의 작성자인지 확인합니다.")
    public String validatePostOwnerForEdit(Long postId) {
        DummyPost post = DUMMY_POSTS.get(postId);
        if (post == null) {
            return postId + "번 게시글을 찾을 수 없습니다.";
        }
        if (!post.authorId().equals(MOCK_CURRENT_USER_ID)) {
            return "본인이 작성한 게시글만 수정할 수 있습니다.";
        }
        return String.format("수정 가능 확인됨 - [게시글 %d번] 제목: %s | 본문: %s",
                post.id(), post.title(), post.content());
    }

    @Tool(description = "게시글 번호(postId)로 글을 조회해 요약하거나 수정안을 만들기 위한 원문을 반환합니다.")
    public String getPostForSummaryOrEdit(Long postId) {
        DummyPost post = DUMMY_POSTS.get(postId);
        if (post == null) {
            return postId + "번 게시글을 찾을 수 없습니다.";
        }
        return String.format(
                "[게시글 %d번] 작성자ID: %d | 제목: %s | 본문: %s",
                post.id(), post.authorId(), post.title(), post.content()
        );
    }

    @Tool(description = "기존 게시글을 수정하기 전에 작성자 권한을 검증하고, 본인 글이면 수정 기준이 되는 기존 제목과 본문을 반환합니다.")
    public String prepareEditDraft(Long postId) {
        DummyPost post = DUMMY_POSTS.get(postId);
        if (post == null) {
            return postId + "번 게시글을 찾을 수 없습니다.";
        }
        if (!post.authorId().equals(MOCK_CURRENT_USER_ID)) {
            return "본인이 작성한 게시글만 수정할 수 있습니다.";
        }
        return String.format(
                "수정 가능(postId=%d) | 기존 제목: %s | 기존 본문: %s",
                post.id(), post.title(), post.content()
        );
    }


}