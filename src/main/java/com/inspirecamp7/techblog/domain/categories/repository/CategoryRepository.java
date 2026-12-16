package com.inspirecamp7.techblog.domain.categories.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.inspirecamp7.techblog.domain.categories.entity.CategoryEntity;

public interface CategoryRepository extends JpaRepository<CategoryEntity, Long> {
}
