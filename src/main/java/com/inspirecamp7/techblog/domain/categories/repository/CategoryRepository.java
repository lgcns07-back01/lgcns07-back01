package com.inspirecamp7.techblog.domain.categories.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.inspirecamp7.techblog.domain.categories.entity.Category;

public interface CategoryRepository extends JpaRepository<Category, Long> {

	boolean existsByName(String name);

	boolean existsByNameAndIdNot(String name, Long id);

	List<Category> findAllByOrderByNameAsc();

	// @Query("""
    // SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END
    // FROM Category c
    // WHERE c.id = :categoryId
    //     AND EXISTS (
    //         SELECT 1
    //         FROM Post p
    //         WHERE p.category.id = c.id
    //     )
    // """)
	// boolean existsPostByCategoryId(@Param("categoryId") Long categoryId);
}
