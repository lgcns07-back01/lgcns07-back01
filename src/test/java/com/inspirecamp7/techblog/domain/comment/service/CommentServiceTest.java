package com.inspirecamp7.techblog.domain.comment.service;

import com.inspirecamp7.techblog.domain.comment.dto.CommentDTO;
import com.inspirecamp7.techblog.domain.comment.entity.Comment;
import com.inspirecamp7.techblog.domain.comment.repository.CommentRepository;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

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
    EntityManager em;

    //댓글 작성자
    User writer;
    //다른 회원
    User other;
    //writer가 쓴 댓글
    Comment comment;

    @BeforeEach
    void setUp() {
        //초기 데이터를 지운다 ( 테스트 종료 시 롤백되어 원래대로 복구된다 )
        writer = saveUser();
        other = saveUser();
        comment = commentRepository.save(Comment.builder()
                .content("첫 댓글")
                .user(writer)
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

}
