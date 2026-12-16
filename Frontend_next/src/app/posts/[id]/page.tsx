"use client"

import Link from "next/link"
import { useParams } from "next/navigation";
import MarkdownViewer from "@/components/post/MarkdownViewer";
import { getMockPostDetail } from "@/mocks/posts";

// "2026-12-15T13:00:00" → "2026년 12월 15일"
function formatDate(value: string) {
  const [year, month, day] = value.slice(0, 10).split("-");
  return `${year}년 ${Number(month)}월 ${Number(day)}일`;
}

// 게시글 상세 화면 (/posts/1, /posts/2 ...)
export default function PostDetailPage() {
  // 주소의 [id] 부분 꺼내기 (항상 글자로 와요)
  const params = useParams<{ id: string }>();

  // TODO: 백엔드 API가 나오면 GET /api/posts/{id} 호출로 바꾸기
  const post = getMockPostDetail(Number(params.id));

  // 글이 없을 때 (예: /posts/999)
  if (!post) {
    return (
      <main className="mx-auto w-full max-w-3xl px-6 py-10 text-center">
        <p className="text-gray-500">게시글을 찾을 수 없어요.</p>
        <Link href="/posts" className="mt-4 inline-block text-emerald-700 hover:underline">
          ← 목록으로
        </Link>
      </main>
    );
  }

  return (
    <main className="mx-auto w-full max-w-3xl px-6 py-10">
      <Link href="/posts" className="text-sm text-gray-500 hover:text-emerald-700">
        ← 목록으로
      </Link>

      <article className="mt-6 rounded-xl border border-gray-200 bg-white p-8 shadow-sm">
        <span className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-medium text-emerald-700">
          {post.categoryName}
        </span>
        <h1 className="mt-3 text-3xl font-bold text-gray-900">{post.title}</h1>
        <p className="mt-3 text-sm text-gray-500">
          <span className="font-medium text-gray-700">{post.nickname}</span>
          {" · "}
          {formatDate(post.createdAt)}
        </p>

        {/* 본문: Markdown을 읽기 좋은 화면으로 */}
        <div className="mt-8 border-t border-gray-100 pt-8">
          <MarkdownViewer content={post.content} />
        </div>
      </article>
    </main>
  );
}