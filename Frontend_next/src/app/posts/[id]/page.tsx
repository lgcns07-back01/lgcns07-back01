"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useParams } from "next/navigation";
import CommentList from "@/components/post/CommentList";
import MarkdownViewer from "@/components/post/MarkdownViewer";
import { formatDate } from "@/lib/format";
import type { PostDetail } from "@/types/post";

const API_URL =
  process.env.NEXT_PUBLIC_API_BASE_URL || "http://localhost:8080";

export default function PostDetailPage() {
  const params = useParams<{ id: string }>();
  const [post, setPost] = useState<PostDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    const controller = new AbortController();

    async function loadPost() {
      setLoading(true);
      setError("");
      setPost(null);

      try {
        const response = await fetch(
          `${API_URL}/api/posts/${params.id}`,
          { signal: controller.signal }
        );

        // 실패해도 백엔드가 { code, message } 를 보내줘요
        const result = await response.json().catch(() => null);

        if (!response.ok) {
          // 백엔드 message를 그대로 보여주기 (예: POST_002 "게시글을 찾을 수 없습니다.")
          throw new Error(result?.message ?? "게시글을 불러오지 못했어요.");
        }

        if (!result?.data) {
          throw new Error("서버 응답을 확인하지 못했어요.");
        }

        setPost(result.data);
      } catch (err) {
        if (controller.signal.aborted) return;

        // fetch 자체가 실패(서버 꺼짐 등)하면 TypeError가 나요
        setError(
          err instanceof TypeError
            ? "서버에 연결하지 못했어요. 잠시 후 다시 시도해 주세요."
            : err instanceof Error
              ? err.message
              : "게시글을 불러오지 못했어요."
        );
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      }
    }

    loadPost();

    return () => controller.abort();
  }, [params.id]);

  if (loading || error || !post) {
    return (
      <main className="mx-auto w-full max-w-3xl px-6 py-10 text-center">
        <p className="text-gray-500">
          {loading
            ? "게시글을 불러오는 중..."
            : error || "게시글을 찾을 수 없어요."}
        </p>
        <Link
          href="/posts"
          className="mt-4 inline-block text-emerald-700 hover:underline"
        >
          ← 목록으로
        </Link>
      </main>
    );
  }

  return (
    <main className="mx-auto w-full max-w-3xl px-6 py-10">
      <Link
        href="/posts"
        className="text-sm text-gray-500 hover:text-emerald-700"
      >
        ← 목록으로
      </Link>

      <article className="mt-6 rounded-xl border border-gray-200 bg-white p-8 shadow-sm">
        <span className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-medium text-emerald-700">
          {post.category.name}
        </span>

        <h1 className="mt-3 text-3xl font-bold text-gray-900">
          {post.title}
        </h1>

        <p className="mt-3 text-sm text-gray-500">
          <span className="font-medium text-gray-700">
            {post.author.nickname}
          </span>
          {" · "}
          {formatDate(post.createdAt)}
        </p>

        <div className="mt-8 border-t border-gray-100 pt-8">
          <MarkdownViewer content={post.content} />
        </div>
      </article>

      <CommentList comments={post.comments ?? []} />
    </main>
  );
}
