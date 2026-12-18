package com.inspirecamp7.techblog.domain.draft.entity;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "draft_edit_previews", indexes = @Index(name = "idx_draft_previews_expiry", columnList = "expires_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DraftEditPreview {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@JdbcTypeCode(SqlTypes.CHAR)
	@Column(name = "request_id", columnDefinition = "CHAR(36)")
	private UUID requestId;

	@Column(nullable = false, updatable = false)
	private Long userId;

	@Column(nullable = false, updatable = false)
	private Long originalPostId;

	@Column(nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
	private LocalDateTime basePostUpdatedAt;

	@ColumnDefault("0")
	@Column(nullable = false, updatable = false)
	private Long basePostVersion;

	@Column(name = "expires_at", nullable = false, columnDefinition = "DATETIME(6)")
	private LocalDateTime expiresAt;

	public DraftEditPreview(Long userId, Long originalPostId, LocalDateTime basePostUpdatedAt,
		Long basePostVersion, LocalDateTime expiresAt) {
		this.userId = userId;
		this.originalPostId = originalPostId;
		this.basePostUpdatedAt = basePostUpdatedAt;
		this.basePostVersion = basePostVersion;
		this.expiresAt = expiresAt;
	}

	public boolean matches(Long postId, LocalDateTime updatedAt, LocalDateTime now) {
		return originalPostId.equals(postId) && basePostUpdatedAt.equals(updatedAt) && isActiveAt(now);
	}

	public boolean renewIfActive(LocalDateTime now, Duration lifetime) {
		if (!isActiveAt(now)) {
			return false;
		}
		expiresAt = now.plus(lifetime);
		return true;
	}

	private boolean isActiveAt(LocalDateTime now) {
		return now.isBefore(expiresAt);
	}
}
