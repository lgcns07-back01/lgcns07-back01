"use client";

import { useState } from "react";
import Pagination from "@/components/post/Pagination";
import PostCard from "@/components/post/PostCard";
import { getMockPostPage } from "@/mocks/posts";

// 한 페이지에 보여줄 글 수 (팀 규칙: 10개)
const PAGE_SIZE = 10;

// 게시글 목록 화면 (/posts)
export default function PostListPage() {
  // 지금 보고 있는 페이지 (0부터)
  const [page, setPage] = useState(0);

  // TODO: 백엔드 게시글 API가 열리면 GET /api/posts?page=&size=10 호출로 바꾸기
  const postPage = getMockPostPage(page, PAGE_SIZE);
  const posts = postPage.content;

  return (
    <main className="mx-auto w-full max-w-5xl px-6 py-10">
      <h1 className="text-3xl font-bold text-gray-900">게시글 목록</h1>

      {posts.length === 0 ? (
        <p className="mt-16 text-center text-gray-500">아직 등록된 게시글이 없어요.</p>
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
        currentPage={postPage.page}
        totalPages={postPage.totalPages}
        onChange={setPage}
      />
    </main>
  );
}