"use client";

import { useEffect, useState } from "react";
import { getCategories } from "@/lib/categories";
import type { Category } from "@/types/post";

type PostFilterProps = {
  categoryId: number | null; // 고른 카테고리 (null = 전체)
  onCategoryChange: (categoryId: number | null) => void;
};

// 게시글 목록 위의 카테고리 버튼: [전체] [Spring Boot] [JPA] ...
// 검색은 헤더 검색(준님 담당)이 맡아요.
export default function PostFilter({ categoryId, onCategoryChange }: PostFilterProps) {
  const [categories, setCategories] = useState<Category[]>([]);

  // 카테고리 목록은 처음 한 번만 가져와요.
  // 실패하거나 카테고리가 없으면 버튼을 안 보여줘요.
  useEffect(() => {
    const controller = new AbortController();
    getCategories(controller.signal)
      .then(setCategories)
      .catch(() => {
        if (!controller.signal.aborted) setCategories([]);
      });
    return () => controller.abort();
  }, []);

  if (categories.length === 0) return null;

  const chip = (active: boolean) =>
    active
      ? "rounded-full bg-emerald-600 px-3.5 py-1.5 text-sm font-medium text-white"
      : "rounded-full border border-gray-200 bg-white px-3.5 py-1.5 text-sm text-gray-600 hover:border-emerald-300 hover:text-emerald-700";

  return (
    <div className="mt-6 flex flex-wrap gap-2" role="group" aria-label="카테고리">
      <button
        type="button"
        onClick={() => onCategoryChange(null)}
        aria-pressed={categoryId === null}
        className={chip(categoryId === null)}
      >
        전체
      </button>
      {categories.map((category) => (
        <button
          key={category.id}
          type="button"
          onClick={() => onCategoryChange(category.id)}
          aria-pressed={categoryId === category.id}
          className={chip(categoryId === category.id)}
        >
          {category.name}
        </button>
      ))}
    </div>
  );
}
