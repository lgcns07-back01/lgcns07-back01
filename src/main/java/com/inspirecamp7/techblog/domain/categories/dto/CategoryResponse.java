package com.inspirecamp7.techblog.domain.categories.dto;

import java.time.LocalDateTime;

import com.inspirecamp7.techblog.domain.categories.entity.CategoryEntity;

public record CategoryResponse(
	Long id,
	String name,
	LocalDateTime createdAt,
	LocalDateTime updatedAt
) {
	public static CategoryResponse from(CategoryEntity entity) {
		return new CategoryResponse(
			entity.getId(),
			entity.getName(),
			entity.getCreatedAt(),
			entity.getUpdatedAt()
		);
	}
}
