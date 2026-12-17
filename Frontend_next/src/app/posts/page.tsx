"use client";

import { useEffect, useState } from "react";
import Pagination from "@/components/post/Pagination";
import PostCard from "@/components/post/PostCard";
import PostFilter from "@/components/post/PostFilter";
import { getPosts } from "@/lib/posts";
import type { PostSummary } from "@/types/post";
import type { PageResponse } from "@/types/api";

const PAGE_SIZE = 10;

export default function PostListPage() {
  const [page, setPage] = useState(0);
  const [categoryId, setCategoryId] = useState<number | null>(null); // null = 전체
  const [keyword, setKeyword] = useState(""); // "" = 검색 안 함
  const [postPage, setPostPage] =
    useState<PageResponse<PostSummary> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    const controller = new AbortController();

    async function loadPosts() {
      setLoading(true);
      setError("");

      try {
        // 주소 만들기·오류 처리는 lib/posts.ts가 해요
        const data = await getPosts(
          { page, size: PAGE_SIZE, categoryId, keyword },
          controller.signal
        );
        setPostPage(data);
      } catch (err) {
        if (controller.signal.aborted) return;
        setError(err instanceof Error ? err.message : "게시글을 불러오지 못했어요.");
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      }
    }

    loadPosts();

    return () => controller.abort();
  }, [page, categoryId, keyword]);

  const posts = postPage?.content ?? [];
  const filtering = categoryId !== null || keyword !== "";

  // 조건이 바뀌면 1페이지(page=0)부터 다시 보여줘요
  function handleCategoryChange(nextCategoryId: number | null) {
    setCategoryId(nextCategoryId);
    setPage(0);
  }

  function handleSearch(nextKeyword: string) {
    setKeyword(nextKeyword);
    setPage(0);
  }

  return (
    <main className="mx-auto w-full max-w-5xl px-6 py-10">
      <h1 className="text-3xl font-bold text-gray-900">
        게시글 목록
      </h1>

      <PostFilter
        categoryId={categoryId}
        keyword={keyword}
        onCategoryChange={handleCategoryChange}
        onSearch={handleSearch}
      />

      {loading ? (
        <p className="mt-16 text-center text-gray-500">
          게시글을 불러오는 중...
        </p>
      ) : error ? (
        <p className="mt-16 text-center text-red-500">
          {error}
        </p>
      ) : posts.length === 0 ? (
        <p className="mt-16 text-center text-gray-500">
          {filtering
            ? "조건에 맞는 게시글이 없어요."
            : "아직 등록된 게시글이 없어요."}
        </p>
      ) : (
        <ul className="mt-8 flex flex-col gap-3">
          {posts.map((post) => (
            <li key={post.id}>
              <PostCard post={post} />
            </li>
          ))}
        </ul>
      )}

      {!loading && !error && postPage && (
        <Pagination
          currentPage={postPage.page}
          totalPages={postPage.totalPages}
          onChange={setPage}
        />
      )}
    </main>
  );
}
