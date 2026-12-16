package com.inspirecamp7.techblog.domain.category.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.inspirecamp7.techblog.domain.category.entity.Category;

public interface CategoryRepository extends JpaRepository<Category, Long> {
}
