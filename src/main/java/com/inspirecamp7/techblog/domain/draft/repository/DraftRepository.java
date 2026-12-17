package com.inspirecamp7.techblog.domain.draft.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import com.inspirecamp7.techblog.domain.draft.entity.Draft;

import jakarta.persistence.LockModeType;

public interface DraftRepository extends JpaRepository<Draft, Long> {

	Optional<Draft> findByIdAndUserId(Long id, Long userId);

	Optional<Draft> findByUserIdAndRequestId(Long userId, UUID requestId);

	Page<Draft> findAllByUserIdOrderByUpdatedAtDescIdDesc(Long userId, Pageable pageable);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Draft> findForUpdateByIdAndUserId(Long id, Long userId);
}
