package com.inspirecamp7.techblog.domain.draft.repository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.inspirecamp7.techblog.domain.draft.entity.Draft;
import com.inspirecamp7.techblog.domain.draft.entity.DraftKind;

import jakarta.persistence.LockModeType;

public interface DraftRepository extends JpaRepository<Draft, Long> {

	Optional<Draft> findByIdAndUserId(Long id, Long userId);

	Optional<Draft> findByUserIdAndRequestId(Long userId, UUID requestId);

	interface PublishTarget {
		Long getCategoryId();
		Long getOriginalPostId();
		Long getVersion();
	}

	// 부모 잠금을 기다리는 동안 초안이 바뀔 수 있으므로 엔티티를 영속성 컨텍스트에 올리지 않는다.
	@Query("""
		select d.category.id as categoryId, d.originalPost.id as originalPostId, d.version as version
		from Draft d where d.id = :draftId and d.user.id = :userId
		""")
	Optional<PublishTarget> findPublishTarget(Long draftId, Long userId);

	interface SummaryRow {
		Long getId();
		DraftKind getKind();
		Long getOriginalPostId();
		Long getCategoryId();
		String getTitle();
		Long getVersion();
		LocalDateTime getUpdatedAt();
	}

	@Query(value = """
		select d.id as id, d.kind as kind, d.originalPost.id as originalPostId, d.category.id as categoryId,
		       d.title as title, d.version as version, d.updatedAt as updatedAt
		from Draft d where d.user.id = :userId
		order by d.updatedAt desc, d.id desc
		""", countQuery = "select count(d) from Draft d where d.user.id = :userId")
	Page<SummaryRow> findSummariesByUserId(Long userId, Pageable pageable);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Draft> findForUpdateByIdAndUserId(Long id, Long userId);
}
