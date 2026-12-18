package com.inspirecamp7.techblog.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse.EditPreview;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.draft.service.DraftPreviewService;
import com.inspirecamp7.techblog.domain.post.dto.PostResponse.Author;
import com.inspirecamp7.techblog.domain.post.dto.PostResponse.Detail;
import com.inspirecamp7.techblog.domain.post.dto.PostResponse.PageData;
import com.inspirecamp7.techblog.domain.post.dto.PostResponse.Summary;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.service.PostService;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.security.details.CustomUserDetails;

// DB 와 OpenAI 없이 도구의 동작만 확인한다
class PostAiToolsTest {

    private static final Long ME = 7L;
    private static final Long OTHER = 8L;

    private final PostService postService = mock(PostService.class);
    private final DraftPreviewService previews = mock(DraftPreviewService.class);
    private final PostAiTools tools = new PostAiTools(postService, previews);
    // 질문 하나 동안 쓰는 보관함. 실제로는 ChatService 가 질문마다 새로 만들어 넘긴다
    private final ChatToolRecord record = new ChatToolRecord();
    private final ToolContext context = new ToolContext(record.toToolContext());

    @BeforeEach
    void login() {
        CustomUserDetails user = mock(CustomUserDetails.class);
        when(user.getId()).thenReturn(ME);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 내_글_목록은_로그인한_사용자_번호로_조회한다() {
        Summary post = new Summary(3L, "JWT 정리", new Author(ME, "me"), null, 0, null, null);
        when(postService.getPosts(0, 10, "createdAt,desc", null, null, ME))
                .thenReturn(new PageData(List.of(post), 0, 10, 1, 1, true, true));

        assertThat(tools.getMyPosts()).contains("3번", "JWT 정리");
    }

    @Test
    void 작성한_글이_없으면_없다고_알려준다() {
        when(postService.getPosts(0, 10, "createdAt,desc", null, null, ME))
                .thenReturn(new PageData(List.of(), 0, 10, 0, 0, true, true));

        assertThat(tools.getMyPosts()).isEqualTo("작성한 게시글이 없습니다.");
    }

    @Test
    void 다른_사람의_글도_조회는_할_수_있다() {
        when(postService.getPost(5L)).thenReturn(post(5L, OTHER));

        assertThat(tools.getPostDetail(5L, context)).contains("제목5", "본문5");
        // 읽기만 한 글은 보관함에 적혀서, 그대로 옮긴 초안을 걸러 낼 수 있다
        assertThat(record.isUnchangedCopy("제목5", "본문5")).isTrue();
    }

    @Test
    void 없는_글이면_오류_대신_안내_문구를_준다() {
        when(postService.getPost(99L)).thenThrow(new BusinessException(PostErrorCode.NOT_FOUND));
        when(previews.openEdit(ME, 99L)).thenThrow(new BusinessException(PostErrorCode.NOT_FOUND));

        assertThat(tools.getPostDetail(99L, context)).startsWith("99번 게시글을 찾을 수 없습니다.");
        assertThat(tools.getMyPostForEdit(99L, context)).startsWith("99번 게시글을 찾을 수 없습니다.");
        assertThat(record.refusal()).isPresent();
    }

    @Test
    void 본인_글은_수정용_원문을_준다() {
        when(previews.openEdit(ME, 3L)).thenReturn(preview(3L));

        assertThat(tools.getMyPostForEdit(3L, context)).contains("postId에 3", "제목3", "본문3");
        assertThat(record.findEdit(ME, 3L)).isPresent();
    }

    @Test
    void 같은_질문에서_같은_글을_두_번_열어도_원문_조회_기록은_한_번만_만든다() {
        when(previews.openEdit(ME, 3L)).thenReturn(preview(3L));

        tools.getMyPostForEdit(3L, context);
        tools.getMyPostForEdit(3L, context);

        verify(previews, times(1)).openEdit(ME, 3L);
    }

    @Test
    void 남의_글은_수정용으로_조회하면_거절하고_본문을_주지_않는다() {
        when(previews.openEdit(ME, 5L)).thenThrow(new BusinessException(DraftErrorCode.DRAFT_INVALID_ORIGINAL_POST));

        assertThat(tools.getMyPostForEdit(5L, context))
                .isEqualTo("본인이 작성한 게시글만 수정할 수 있습니다.")
                .doesNotContain("본문5");
        // 거절이 보관함에 적혀서, 그 뒤에 AI 가 새 글 초안으로 바꿔 써도 서버가 막는다
        assertThat(record.refusal()).contains(ChatToolRecord.NOT_MY_POST);
    }

    @Test
    void 로그인_정보가_없으면_조회하지_않는다() {
        SecurityContextHolder.clearContext();

        assertThatThrownBy(tools::getMyPosts).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> tools.getMyPostForEdit(3L, context)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(postService, previews);
    }

    private EditPreview preview(Long id) {
        return new EditPreview(UUID.randomUUID(), id, 0L, LocalDateTime.of(2026, 12, 18, 9, 40), 1L,
                "제목" + id, "본문" + id, Instant.parse("2026-12-18T01:10:00Z"));
    }

    private Detail post(Long id, Long authorId) {
        return new Detail(id, "제목" + id, "본문" + id, new Author(authorId, "user" + authorId),
                null, 0, List.of(), null, null, 0L);
    }
}
