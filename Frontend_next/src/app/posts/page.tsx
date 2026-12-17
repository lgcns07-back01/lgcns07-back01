"use client";

import { useEffect, useState } from "react";
import Pagination from "@/components/post/Pagination";
import PostCard from "@/components/post/PostCard";
import type { PostSummary } from "@/types/post";
import type { PageResponse } from "@/types/api";

const PAGE_SIZE = 10;
const API_URL =
  process.env.NEXT_PUBLIC_API_BASE_URL || "http://localhost:8080";

export default function PostListPage() {
  const [page, setPage] = useState(0);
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
        const response = await fetch(
          `${API_URL}/api/posts?page=${page}&size=${PAGE_SIZE}&sort=createdAt,desc`,
          { signal: controller.signal }
        );

        if (!response.ok) {
          throw new Error("게시글을 불러오지 못했어요.");
        }

        const result = await response.json();
        setPostPage(result.data);
      } catch (err) {
        if (controller.signal.aborted) return;

        setError(
          err instanceof Error
            ? err.message
            : "서버 연결에 실패했어요."
        );
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      }
    }

    loadPosts();

    return () => controller.abort();
  }, [page]);

  const posts = postPage?.content ?? [];

  return (
    <main className="mx-auto w-full max-w-5xl px-6 py-10">
      <h1 className="text-3xl font-bold text-gray-900">
        게시글 목록
      </h1>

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
          아직 등록된 게시글이 없어요.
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
