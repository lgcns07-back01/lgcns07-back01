package com.inspirecamp7.techblog.domain.draft.entity;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.type.SqlTypes;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.post.entity.Post;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.global.common.BaseEntity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
	name = "drafts",
	uniqueConstraints = {
		@UniqueConstraint(
			name = Draft.USER_REQUEST_CONSTRAINT,
			columnNames = {"user_id", "request_id"}
		)
	},
	indexes = {
		@Index(
			name = "idx_drafts_user_updated_id",
			columnList = "user_id, updated_at, id"
		)
	}
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Draft extends BaseEntity {

	public static final String USER_REQUEST_CONSTRAINT = "uk_drafts_user_request";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, updatable = false)
	private User user;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10, updatable = false)
	private DraftKind kind;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "original_post_id", updatable = false)
	@OnDelete(action = OnDeleteAction.SET_NULL)
	private Post originalPost;

	@Column(
		name = "base_post_updated_at",
		columnDefinition = "DATETIME(6)",
		updatable = false
	)
	private LocalDateTime basePostUpdatedAt;

	@ColumnDefault("0")
	@Column(updatable = false)
	private Long basePostVersion;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "category_id")
	@OnDelete(action = OnDeleteAction.SET_NULL)
	private Category category;

	@Column(nullable = false, length = 255)
	private String title;

	@Column(nullable = false, columnDefinition = "LONGTEXT")
	private String content;

	@JdbcTypeCode(SqlTypes.CHAR)
	@Column(
		name = "request_id",
		nullable = false,
		columnDefinition = "CHAR(36)",
		updatable = false
	)
	private UUID requestId;

	@Version
	@Column(nullable = false)
	private Long version;

	private Draft(
		User user,
		DraftKind kind,
		Category category,
		String title,
		String content,
		UUID requestId
	) {
		this.user = Objects.requireNonNull(user);
		this.kind = Objects.requireNonNull(kind);
		this.requestId = Objects.requireNonNull(requestId);

		update(category, title, content);
	}

	public static Draft createNew(
		User user,
		Category category,
		String title,
		String content,
		UUID requestId
	) {
		return new Draft(user, DraftKind.NEW, category, title, content, requestId);
	}

	public static Draft createEdit(
		User user,
		Post originalPost,
		LocalDateTime basePostUpdatedAt,
		Long basePostVersion,
		Category category,
		String title,
		String content,
		UUID requestId
	) {
		Draft draft = new Draft(user, DraftKind.EDIT, category, title, content, requestId);
		draft.originalPost = Objects.requireNonNull(originalPost);
		draft.basePostUpdatedAt = Objects.requireNonNull(basePostUpdatedAt);
		draft.basePostVersion = Objects.requireNonNull(basePostVersion);
		return draft;
	}

	public void update(
		Category category,
		String title,
		String content
	) {
		this.category = category;
		this.title = title == null ? "" : title;
		this.content = content == null ? "" : content;
	}

	public boolean isAuthor(Long userId) {
		return user.getId().equals(userId);
	}

	public boolean isNew() {
		return kind == DraftKind.NEW;
	}

	public boolean isEdit() {
		return kind == DraftKind.EDIT;
	}

	public boolean isOriginalPostDeleted() {
		return isEdit() && originalPost == null;
	}
}
