package com.inspirecamp7.techblog.domain.comment.entity;

import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.global.common.BaseEntity;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "comments")
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter @Setter
public class Comment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    // N:1 에서 N쪽 (댓글을 쓴 회원)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // N:1 에서 N쪽 (댓글이 달린 게시글)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id", nullable = false)
    private Post post;

}
