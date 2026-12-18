package com.inspirecamp7.techblog.domain.comment.service;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;
import com.inspirecamp7.techblog.domain.comment.dto.CommentDTO;
import com.inspirecamp7.techblog.domain.comment.entity.Comment;
import com.inspirecamp7.techblog.domain.comment.exception.CommentErrorCode;
import com.inspirecamp7.techblog.domain.comment.repository.CommentRepository;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.domain.post.repository.PostRepository;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.exception.UserErrorCode;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.global.exception.BusinessException;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * CommentService 테스트
 * - 내 컴퓨터의 실제 DB(appdb)를 사용한다
 * - @Transactional 로 각 테스트가 끝나면 롤백되므로 테스트끼리 데이터가 섞이지 않는다.
 */

@SpringBootTest
@Transactional
class CommentServiceTest {

    @Autowired
    CommentService commentService;

    @Autowired
    CommentRepository commentRepository;

    @Autowired
    UserRepository userRepository;

    @Autowired
    PostRepository postRepository;

    @Autowired
    CategoryRepository categoryRepository;

    @Autowired
    EntityManager em;

    //댓글 작성자
    User writer;
    //다른 회원
    User other;
    //댓글이 달릴 게시글
    Post post;
    //writer가 쓴 댓글
    Comment comment;

    @BeforeEach
    void setUp() {
        //테스트마다 회원 2명과 댓글 1개를 새로 만든다 ( 테스트 종료 시 롤백되어 DB에 남지 않는다 )
        writer = saveUser();
        other = saveUser();
        Category category = categoryRepository.save(Category.builder()
                .name(UUID.randomUUID().toString())
                .build());
        post = postRepository.save(new Post(writer, category, "댓글 테스트 글", "본문"));
        comment = commentRepository.save(Comment.builder()
                .content("첫 댓글")
                .user(writer)
                .post(post)
                .build());

        flushAndClear();
    }

    // ===== Helper =====
    private User saveUser() {
        String name = UUID.randomUUID().toString();
        return userRepository.save(User.builder()
                .email(name + "@test.com")
                .nickname(name)
                .password("password123")
                .build());
    }

    private void flushAndClear() {
        em.flush();
        em.clear();
    }

    private CommentDTO.Request request(String content) {
        return CommentDTO.Request.builder()
                .content(content)
                .build();
    }

    @Nested
    @DisplayName("댓글 등록 createComment()")
    class Create {

        //등록하면 로그인한 회원이 작성자로 저장된다 -> 내용·작성자 id·닉네임이 맞음
        @Test
        @DisplayName("등록하면 로그인한 회원이 작성자로 저장된다")
        void createComment() {
            CommentDTO.Response response = commentService.createComment(post.getId(), request("새 댓글"), writer.getId());

            assertThat(response.getId()).isNotNull();
            assertThat(response.getContent()).isEqualTo("새 댓글");
            assertThat(response.getAuthor().getId()).isEqualTo(writer.getId());
            assertThat(response.getAuthor().getNickname()).isEqualTo(writer.getNickname());

            // DB 에서 다시 꺼내 확인
            flushAndClear();
            Comment saved = commentRepository.findById(response.getId()).orElseThrow();
            assertThat(saved.getUser().getId()).isEqualTo(writer.getId());
            assertThat(saved.getPost().getId()).isEqualTo(post.getId());
        }

        @Test
        @DisplayName("존재하지 않는 게시글 id에 댓글 등록 시 404 BusinessException")
        void createComment_postNotFound() {
            assertThatThrownBy(() -> commentService.createComment(9999L, request("새 댓글"), writer.getId()))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(PostErrorCode.NOT_FOUND);
        }

        //없는 회원 id로 등록한다 -> USER_NOT_FOUND
        @Test
        @DisplayName("존재하지 않는 회원 id로 댓글 등록 시 404 BusinessException")
        void createComment_userNotFound() {
            assertThatThrownBy(() -> commentService.createComment(post.getId(), request("새 댓글"), 9999L))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(UserErrorCode.USER_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("댓글 수정 updateComment()")
    class Update {
        
        //작성자 본인이 수정 -> 내용이 바뀜
        @Test
        @DisplayName("작성자 본인이 수정하면 내용이 바뀐다")
        void updateComment() {
            CommentDTO.Response response = commentService.updateComment(comment.getId(), request("수정 댓글"), writer.getId());

            assertThat(response.getContent()).isEqualTo("수정 댓글");

            flushAndClear();
            Comment updated = commentRepository.findById(comment.getId()).orElseThrow();
            assertThat(updated.getContent()).isEqualTo("수정 댓글");
        }

        //다른 회원이 수정 -> COMMENT_FORBIDDEN(403), 내용은 그대로
        @Test
        @DisplayName("다른 회원이 수정하면 403 BusinessException, 내용은 그대로")
        void updateComment_commentForbidden() {
            assertThatThrownBy(() -> commentService.updateComment(comment.getId(), request("남이 고친 댓글"), other.getId()))
                    .isInstanceOf(BusinessException.class)
                    .hasMessage("본인이 작성한 댓글만 수정·삭제할 수 있습니다.")
                    .extracting("errorCode").isEqualTo(CommentErrorCode.COMMENT_FORBIDDEN);

            Comment notChanged = commentRepository.findById(comment.getId()).orElseThrow();
            assertThat(notChanged.getContent()).isEqualTo("첫 댓글");
        }

        //없는 댓글 수정 -> COMMENT_NOT_FOUND(404)
        @Test
        @DisplayName("없는 댓글을 수정하면 404 BusinessException")
        void updateComment_commentNotFound() {
            assertThatThrownBy(() -> commentService.updateComment(9999L, request("수정 댓글"), writer.getId()))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(CommentErrorCode.COMMENT_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("댓글 삭제 deleteComment()")
    class Delete {
        
        //작성자 본인이 삭제 -> 댓글이 없어짐, 회원은 남음
        @Test
        @DisplayName("작성자 본인이 삭제하면 댓글은 없어지지만 회원은 남는다")
        void deleteComment() {
            commentService.deleteComment(comment.getId(), writer.getId());
            flushAndClear();

            assertThat(commentRepository.existsById(comment.getId())).isFalse();
            assertThat(userRepository.existsById(writer.getId())).isTrue();
        }

        //다른 회원이 삭제 -> COMMENT_FORBIDDEN(403), 댓글은 남음
        @Test
        @DisplayName("다른 회원이 삭제하면 403 BusinessException, 댓글은 남음")
        void deleteComment_commentForbidden() {
            assertThatThrownBy(() -> commentService.deleteComment(comment.getId(), other.getId()))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(CommentErrorCode.COMMENT_FORBIDDEN);

            assertThat(commentRepository.existsById(comment.getId())).isTrue();
        }

        //없는 댓글 삭제 -> COMMENT_NOT_FOUND(404)
        @Test
        @DisplayName("없는 댓글을 삭제하면 404 BusinessException")
        void deleteComment_commentNotFound() {
            assertThatThrownBy(() -> commentService.deleteComment(9999L, writer.getId()))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(CommentErrorCode.COMMENT_NOT_FOUND);
        }
    }
}
