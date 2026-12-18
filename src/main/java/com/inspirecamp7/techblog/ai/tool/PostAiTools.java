package com.inspirecamp7.techblog.ai.tool;

import java.util.stream.Collectors;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse.EditPreview;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.draft.service.DraftPreviewService;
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
    private final DraftPreviewService draftPreviewService;

    public PostAiTools(PostService postService, DraftPreviewService draftPreviewService) {
        this.postService = postService;
        this.draftPreviewService = draftPreviewService;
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

    @Tool(description = "게시글 번호로 게시글 하나의 제목, 작성자 닉네임, 본문을 조회합니다. 게시글 내용을 묻거나 요약할 때, 다른 글을 참고해서 새 글을 쓸 때 사용합니다. 그 글을 고쳐 달라는 요청에는 사용하지 않습니다.")
    public String getPostDetail(@ToolParam(description = "조회할 게시글 번호") Long postId, ToolContext toolContext) {
        Detail post = findPost(postId);
        if (post == null) {
            return notFound(postId);
        }
        // 읽기만 한 글을 적어 둔다. AI 가 원문을 그대로 초안으로 주면 ChatService 가 뺀다
        ChatToolRecord.from(toolContext).rememberRead(post.id(), post.title(), post.content());
        // 참고해서 새 글을 쓸 때 이 번호가 초안에 붙으면, 저장할 때 원래 글을 덮어쓰게 된다
        return "[읽기용 게시글 %d번. 이 번호는 초안의 postId에 넣지 않는다]\n제목: %s\n작성자: %s\n본문:\n%s"
                .formatted(post.id(), post.title(), post.author().nickname(), post.content());
    }

    @Tool(description = "글을 고쳐 달라는 요청(더 쉽게, 더 짧게, 제목만 변경 포함)에 반드시 사용합니다. 글을 참고해서 새 글을 쓰는 요청에는 사용하지 않습니다. 로그인한 사용자가 작성자인지 확인하고, 본인 글이면 기존 제목과 본문을 반환합니다.")
    public String getMyPostForEdit(@ToolParam(description = "수정할 게시글 번호") Long postId, ToolContext toolContext) {
        Long userId = currentUserId();
        if (postId == null) {
            return notFound(null);
        }
        EditPreview preview;
        try {
            // 작성자 확인과 원문 조회 기록은 Draft 의 openEdit 이 한 번에 한다
            // 같은 질문에서 같은 글을 또 읽으면 보관함이 처음 받은 것을 준다
            preview = ChatToolRecord.from(toolContext)
                    .openEdit(userId, postId, () -> draftPreviewService.openEdit(userId, postId));
        } catch (BusinessException e) {
            if (e.getErrorCode() == PostErrorCode.NOT_FOUND) {
                return notFound(postId);
            }
            // 남의 글이면 본문을 AI 에게 넘기지 않는다
            if (e.getErrorCode() == DraftErrorCode.DRAFT_INVALID_ORIGINAL_POST) {
                return "본인이 작성한 게시글만 수정할 수 있습니다.";
            }
            throw e;
        }
        // requestId 와 기준 시각은 AI 에게 주지 않는다. ChatService 가 응답에 붙인다
        return "[수정 가능] 이 글을 고친 초안에는 postId에 %d을 넣는다\n기존 제목: %s\n기존 본문:\n%s"
                .formatted(preview.originalPostId(), preview.title(), preview.content());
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