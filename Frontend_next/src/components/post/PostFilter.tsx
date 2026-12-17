"use client";

import { useEffect, useState, type FormEvent } from "react";
import { getCategories } from "@/lib/categories";
import type { Category } from "@/types/post";

type PostFilterProps = {
  categoryId: number | null; // 고른 카테고리 (null = 전체)
  keyword: string; // 지금 적용된 검색어
  onCategoryChange: (categoryId: number | null) => void;
  onSearch: (keyword: string) => void;
};

// 게시글 목록 위의 필터: [전체] [Spring Boot] [JPA] ...   [검색창][검색]
export default function PostFilter({
  categoryId,
  keyword,
  onCategoryChange,
  onSearch,
}: PostFilterProps) {
  const [categories, setCategories] = useState<Category[]>([]);
  const [input, setInput] = useState(keyword); // 검색창에 치는 중인 글자
  const [shownKeyword, setShownKeyword] = useState(keyword);

  // 헤더 검색이나 뒤로 가기로 검색어(주소)가 바뀌면 검색창 글자도 맞춰요.
  // (useEffect 대신 렌더링 중에 비교해서 바꾸는 React 권장 방식)
  if (keyword !== shownKeyword) {
    setShownKeyword(keyword);
    setInput(keyword);
  }

  // 카테고리 목록은 처음 한 번만 가져와요.
  // 실패하면 카테고리 버튼만 안 보이고, 검색은 그대로 쓸 수 있어요.
  useEffect(() => {
    const controller = new AbortController();
    getCategories(controller.signal)
      .then(setCategories)
      .catch(() => {
        if (!controller.signal.aborted) setCategories([]);
      });
    return () => controller.abort();
  }, []);

  // 글자를 칠 때마다가 아니라, 검색 버튼(또는 Enter)을 누를 때만 검색해요.
  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    onSearch(input.trim());
  }

  const chip = (active: boolean) =>
    active
      ? "rounded-full bg-emerald-600 px-3.5 py-1.5 text-sm font-medium text-white"
      : "rounded-full border border-gray-200 bg-white px-3.5 py-1.5 text-sm text-gray-600 hover:border-emerald-300 hover:text-emerald-700";

  return (
    <div className="mt-6 flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
      {categories.length > 0 && (
        <div className="flex flex-wrap gap-2" role="group" aria-label="카테고리">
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
      )}

      <form onSubmit={handleSubmit} role="search" className="flex gap-2 sm:ml-auto">
        <input
          type="search"
          value={input}
          onChange={(event) => setInput(event.target.value)}
          placeholder="제목, 내용 검색"
          aria-label="게시글 검색어"
          maxLength={100}
          className="w-full rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm outline-none focus:border-emerald-500 sm:w-56"
        />
        <button
          type="submit"
          className="shrink-0 rounded-lg bg-emerald-600 px-4 py-2 text-sm font-medium text-white hover:bg-emerald-700"
        >
          검색
        </button>
      </form>
    </div>
  );
}
