"use client";

import Link from "next/link";
import { MessageCircle } from "lucide-react";
import { useEffect, useState } from "react";
import { getCurrentUser } from "@/lib/signup";

type Post = { id: number; title: string; author: { id: number; nickname: string }; category: { id: number; name: string }; commentCount: number; createdAt: string; updatedAt: string };
type PostPage = { content: Post[]; page: number; size: number; totalElements: number; totalPages: number; first: boolean; last: boolean };

export default function MyPostsPage() {
  const [posts, setPosts] = useState<Post[]>([]);
  const [status, setStatus] = useState<"loading" | "ready" | "login" | "error">("loading");
  const [total, setTotal] = useState(0);
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    const signal = controller.signal;
    setStatus("loading");
    setPosts([]);
    async function load() {
      try {
        if (!sessionStorage.getItem("accessToken")) { setStatus("login"); return; }
        const user = await getCurrentUser(signal);
        const base = process.env.NEXT_PUBLIC_API_BASE_URL || process.env.NEXT_PUBLIC_AUTH_API_URL;
        if (!base) throw new Error("Missing API URL");
        const token = sessionStorage.getItem("accessToken");
        if (!token) throw new Error("Login required");
        const all = new Map<number, Post>();
        let page = 0;
        let result: PostPage;
        do {
          const query = new URLSearchParams({ userId: String(user.id), page: String(page), size: "10", sort: "createdAt,desc" });
          const response = await fetch(`${base.replace(/\/$/, "")}/api/posts?${query}`, { signal, headers: { Authorization: `Bearer ${token}` }, cache: "no-store" });
          if (!response.ok) throw new Error("Request failed");
          result = (await response.json()).data;
          if (!Array.isArray(result?.content) || result.page !== page || !Number.isInteger(result.totalPages)) throw new Error("Invalid response");
          for (const post of result.content) if (post.author.id === user.id) all.set(post.id, post);
          page++;
        } while (!result.last && page < result.totalPages);
        if (!signal.aborted && sessionStorage.getItem("accessToken") === token) {
          setPosts(Array.from(all.values())); setTotal(all.size); setStatus("ready");
        }
      } catch {
        if (!signal.aborted) setStatus(sessionStorage.getItem("accessToken") ? "error" : "login");
      }
    }
    void load();
    return () => controller.abort();
  }, [retry]);

  return <main className="mx-auto w-full max-w-4xl px-6 py-10">
    <h1 className="text-3xl font-bold text-gray-900">내 게시글</h1>
    <p className="mt-3 text-sm text-gray-500">내가 작성한 게시글을 확인할 수 있어요.</p>
    {status === "loading" && <p role="status" className="mt-12 text-center text-gray-500">게시글을 불러오는 중입니다.</p>}
    {status === "login" && <p className="mt-12 text-center text-gray-500">로그인 후 내 게시글을 확인할 수 있어요.</p>}
    {status === "error" && <p role="alert" className="mt-12 text-center text-gray-500">게시글을 불러오지 못했어요. <button className="underline" onClick={() => setRetry(n => n + 1)}>다시 시도</button></p>}
    {status === "ready" && <>
      <p className="mb-3 mt-8 text-sm text-gray-500">전체 {total}개 게시글</p>
      <ul className="divide-y divide-gray-200 border-y border-gray-200">
        {posts.map(post => <li key={post.id}>
          <Link href={`/posts/${post.id}`} className="group flex items-center justify-between gap-4 px-3 py-5 transition-colors hover:bg-gray-50">
            <div className="min-w-0">
              <p className="text-xs font-medium text-emerald-700">{post.category.name}</p>
              <h2 className="mt-2 break-words text-lg font-medium text-gray-900 group-hover:text-emerald-700">{post.title}</h2>
              <div className="mt-2 flex flex-wrap gap-3 text-sm text-gray-500"><time dateTime={post.createdAt}>{post.createdAt.slice(0, 10).replaceAll("-", ".")}</time><span className="inline-flex items-center gap-1" aria-label={`댓글 ${post.commentCount}개`}><MessageCircle size={16} strokeWidth={1.75} aria-hidden="true" />{post.commentCount}</span></div>
            </div>
            <span aria-hidden="true" className="text-xl text-gray-400">›</span>
          </Link>
        </li>)}
        {posts.length === 0 && <li className="py-14 text-center text-sm text-gray-500">작성한 게시글이 없습니다.</li>}
      </ul>
    </>}
  </main>;
}
