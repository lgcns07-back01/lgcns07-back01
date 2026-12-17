package com.inspirecamp7.techblog.domain.draft.repository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.inspirecamp7.techblog.domain.draft.entity.DraftEditPreview;

import jakarta.persistence.LockModeType;

public interface DraftEditPreviewRepository extends JpaRepository<DraftEditPreview, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<DraftEditPreview> findForUpdateByUserIdAndRequestId(Long userId, UUID requestId);

	@Modifying
	@Query("delete from DraftEditPreview p where p.expiresAt <= :now")
	int deleteExpired(LocalDateTime now);
}
