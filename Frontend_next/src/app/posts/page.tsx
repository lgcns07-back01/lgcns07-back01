"use client";

import { useState } from "react";
import Pagination from "@/components/post/Pagination";
import PostCard from "@/components/post/PostCard";
import type { PageResponse } from "@/types/api";
import type { PostSummary } from "@/types/post";


// 한 페이지에 보여줄 글 수 (팀 규칙: 10개)


// 게시글 목록 화면 (/posts)
export default function PostListPage() {
  // 지금 보고 있는 페이지 (0부터)
  const [page, setPage] = useState(0);

  // TODO: 실제 목록 API 연동 후 응답으로 교체 (페이지 크기 10).
  const [postPage] = useState<PageResponse<PostSummary>>({ content: [], totalPages: 0, number: 0 });
  const posts = postPage.content;

  return (
    <main className="mx-auto w-full max-w-5xl px-6 py-10">
      <h1 className="text-3xl font-bold text-gray-900">게시글 목록</h1>

      {posts.length === 0 ? (
        <p className="mt-16 text-center text-gray-500">게시글 목록 API 연결 준비 중이에요.</p>
      ) : (
               <ul className="mt-8 flex flex-col gap-3">
          {posts.map((post) => (
            <li key={post.id}>
              <PostCard post={post} />
            </li>
          ))}
        </ul>
      )}

      <Pagination
        currentPage={page}
        totalPages={postPage.totalPages}
        onChange={setPage}
      />
    </main>
  );
}