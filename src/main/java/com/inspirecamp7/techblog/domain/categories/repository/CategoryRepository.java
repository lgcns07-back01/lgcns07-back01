package com.inspirecamp7.techblog.domain.categories.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import com.inspirecamp7.techblog.domain.categories.entity.Category;

import jakarta.persistence.LockModeType;

public interface CategoryRepository extends JpaRepository<Category, Long> {

	boolean existsByName(String name);

	boolean existsByNameAndIdNot(String name, Long id);

	List<Category> findAllByOrderByNameAsc();

	// 여러 게시글은 같은 카테고리를 참조할 수 있지만, 저장이 끝날 때까지 삭제는 대기한다.
	@Lock(LockModeType.PESSIMISTIC_READ)
	Optional<Category> findForPostById(Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Category> findForUpdateById(Long id);
}
