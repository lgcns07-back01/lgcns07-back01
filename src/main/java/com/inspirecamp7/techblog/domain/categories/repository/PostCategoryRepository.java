package com.inspirecamp7.techblog.domain.categories.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;

import com.inspirecamp7.techblog.domain.categories.entity.Category;

import jakarta.persistence.LockModeType;

// 일반 카테고리 조회와 분리한다. findById는 같은 트랜잭션에서 이미 잠근 엔티티를 재사용한다.
public interface PostCategoryRepository extends Repository<Category, Long> {

	@Lock(LockModeType.PESSIMISTIC_READ)
	Optional<Category> findById(Long id);
}
