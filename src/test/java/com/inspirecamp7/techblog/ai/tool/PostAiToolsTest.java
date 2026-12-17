package com.inspirecamp7.techblog.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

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
    private final PostAiTools tools = new PostAiTools(postService);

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

        assertThat(tools.getPostDetail(5L)).contains("제목5", "본문5");
    }

    @Test
    void 없는_글이면_오류_대신_안내_문구를_준다() {
        when(postService.getPost(99L)).thenThrow(new BusinessException(PostErrorCode.NOT_FOUND));

        assertThat(tools.getPostDetail(99L)).startsWith("99번 게시글을 찾을 수 없습니다.");
        assertThat(tools.getMyPostForEdit(99L)).startsWith("99번 게시글을 찾을 수 없습니다.");
    }

    @Test
    void 본인_글은_수정용_원문을_준다() {
        when(postService.getPost(3L)).thenReturn(post(3L, ME));

        assertThat(tools.getMyPostForEdit(3L)).contains("postId: 3", "제목3", "본문3");
    }

    @Test
    void 남의_글은_수정용으로_조회하면_거절하고_본문을_주지_않는다() {
        when(postService.getPost(5L)).thenReturn(post(5L, OTHER));

        assertThat(tools.getMyPostForEdit(5L))
                .isEqualTo("본인이 작성한 게시글만 수정할 수 있습니다.")
                .doesNotContain("본문5");
    }

    @Test
    void 로그인_정보가_없으면_조회하지_않는다() {
        SecurityContextHolder.clearContext();

        assertThatThrownBy(tools::getMyPosts).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> tools.getMyPostForEdit(3L)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(postService);
    }

    private Detail post(Long id, Long authorId) {
        return new Detail(id, "제목" + id, "본문" + id, new Author(authorId, "user" + authorId),
                null, 0, List.of(), null, null, 0L);
    }
}
