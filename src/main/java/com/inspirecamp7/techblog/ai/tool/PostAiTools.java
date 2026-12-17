package com.inspirecamp7.techblog.ai.tool;

import java.util.stream.Collectors;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.inspirecamp7.techblog.domain.post.dto.PostResponse.Detail;
import com.inspirecamp7.techblog.domain.post.dto.PostResponse.PageData;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.service.PostService;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import com.inspirecamp7.techblog.global.security.details.CustomUserDetails;
import com.inspirecamp7.techblog.global.security.exception.AuthErrorCode;

/**
 * 챗봇이 우리 서비스의 게시글을 조회할 때 쓰는 도구 모음.
 * 조회만 한다. 등록과 수정은 사용자가 화면에서 초안을 확인한 뒤 저장 버튼으로 한다.
 */
@Component
public class PostAiTools {

    private static final int MY_POSTS_SIZE = 10;   // 목록은 최근 글 몇 개까지만 AI 에게 준다

    private final PostService postService;

    public PostAiTools(PostService postService) {
        this.postService = postService;
    }

    @Tool(description = "현재 로그인한 사용자 본인이 작성한 최근 게시글의 번호와 제목 목록을 조회합니다. 본문은 포함되지 않습니다.")
    public String getMyPosts() {
        PageData posts = postService.getPosts(0, MY_POSTS_SIZE, "createdAt,desc", null, null, currentUserId());
        if (posts.content().isEmpty()) {
            return "작성한 게시글이 없습니다.";
        }
        return posts.content().stream()
                .map(post -> "- [%d번] %s".formatted(post.id(), post.title()))
                .collect(Collectors.joining("\n",
                        "내 게시글 전체 %d개 중 최근 %d개:\n".formatted(posts.totalElements(), posts.content().size()), ""));
    }

    @Tool(description = "게시글 번호로 게시글 하나의 제목, 작성자 닉네임, 본문을 조회합니다. 게시글 내용을 묻거나 요약할 때 사용합니다.")
    public String getPostDetail(@ToolParam(description = "조회할 게시글 번호") Long postId) {
        Detail post = findPost(postId);
        if (post == null) {
            return notFound(postId);
        }
        // 참고해서 새 글을 쓸 때 이 번호가 초안에 붙으면, 저장할 때 원래 글을 덮어쓰게 된다
        return "[읽기용 게시글 %d번. 이 번호는 초안의 postId에 넣지 않는다]\n제목: %s\n작성자: %s\n본문:\n%s"
                .formatted(post.id(), post.title(), post.author().nickname(), post.content());
    }

    @Tool(description = "기존 게시글의 수정 초안을 만들기 전에 사용합니다. 로그인한 사용자가 작성자인지 확인하고, 본인 글이면 기존 제목과 본문을 반환합니다.")
    public String getMyPostForEdit(@ToolParam(description = "수정할 게시글 번호") Long postId) {
        Long userId = currentUserId();
        Detail post = findPost(postId);
        if (post == null) {
            return notFound(postId);
        }
        // 남의 글이면 본문을 AI 에게 넘기지 않는다
        if (!post.author().id().equals(userId)) {
            return "본인이 작성한 게시글만 수정할 수 있습니다.";
        }
        // TODO 본인 확인 후 userId, post.id(), post.updatedAt()을 정밀도 손실 없이 이번 생성 요청에만 기록한다.
        return "[수정 가능] postId: %d\n기존 제목: %s\n기존 본문:\n%s"
                .formatted(post.id(), post.title(), post.content());
    }

    // 글이 없으면 null. 오류로 끝내지 않고 AI 가 "없는 글"이라고 안내할 수 있게 한다
    private Detail findPost(Long postId) {
        if (postId == null) {
            return null;
        }
        try {
            return postService.getPost(postId);
        } catch (BusinessException e) {
            if (e.getErrorCode() == PostErrorCode.NOT_FOUND) {
                return null;
            }
            throw e;
        }
    }

    // 뒤의 안내가 없으면 AI 가 "제공된 문서에서 확인할 수 없습니다"라고 답해서 글이 없다는 뜻이 안 전해진다
    private String notFound(Long postId) {
        return postId == null ? "게시글 번호가 필요합니다."
                : postId + "번 게시글을 찾을 수 없습니다. [이 문장을 그대로 answer에 쓴다]";
    }

    // 사용자 번호는 AI 에게 인자로 받지 않는다. 서버가 JWT 로 확인한 로그인 사용자만 믿는다
    private Long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails user) {
            return user.getId();
        }
        throw new BusinessException(AuthErrorCode.UNAUTHORIZED);
    }
}
