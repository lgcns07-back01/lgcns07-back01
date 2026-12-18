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

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Category> findForUpdateById(Long id);
}
