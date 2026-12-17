package com.inspirecamp7.techblog.domain.draft.service;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import com.inspirecamp7.techblog.domain.draft.dto.DraftRequest;
import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse;
import com.inspirecamp7.techblog.domain.draft.entity.Draft;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class DraftCreationHelper {

	private final DraftCreationTransactions transactions;

	DraftResponse.Saved create(Long userId, DraftRequest.Create request) {
		try {
			return transactions.createOrGet(userId, request);
		} catch (DataIntegrityViolationException failure) {
			if (!isDuplicateRequest(failure)) {
				throw failure;
			}
			// 실패한 저장 트랜잭션이 롤백된 뒤 새 읽기 트랜잭션에서 승자를 찾는다.
			return transactions.findSavedDraft(userId, request.requestId()).orElseThrow(() -> failure);
		}
	}

	private boolean isDuplicateRequest(DataIntegrityViolationException failure) {
		for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
			if (cause instanceof ConstraintViolationException violation) {
				String name = violation.getConstraintName();
				return Draft.USER_REQUEST_CONSTRAINT.equalsIgnoreCase(name)
					|| ("drafts." + Draft.USER_REQUEST_CONSTRAINT).equalsIgnoreCase(name);
			}
		}
		return false;
	}
}
