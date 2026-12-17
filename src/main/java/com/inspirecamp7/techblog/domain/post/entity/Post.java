package com.inspirecamp7.techblog.domain.post.entity;

import org.hibernate.annotations.ColumnDefault;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.global.common.BaseEntity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "posts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post extends BaseEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Version
	@ColumnDefault("0")
	@Column(nullable = false)
	private Long version;

	@Column(nullable = false)
	private String title;

	@Column(nullable = false, columnDefinition = "LONGTEXT")
	private String content;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "category_id", nullable = false)
	private Category category;

	public Post(User user, Category category, String title, String content) {
		this.user = user;
		update(category, title, content);
	}

	public void update(Category category, String title, String content) {
		this.category = category;
		this.title = title;
		this.content = content;
	}

	public boolean isAuthor(Long userId) {
		return user.getId().equals(userId);
	}
}
