package com.inspirecamp7.techblog.domain.categories.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.inspirecamp7.techblog.domain.categories.entity.Category;

public interface CategoryRepository extends JpaRepository<Category, Long> {

	boolean existsByName(String name);

	boolean existsByNameAndIdNot(String name, Long id);

	List<Category> findAllByOrderByNameAsc();
}
