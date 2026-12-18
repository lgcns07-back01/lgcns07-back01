"use client";

import Link from "next/link";
import { MessageCircle, FileText, AlertCircle, RefreshCw, ChevronRight } from "lucide-react";
import { useEffect, useState } from "react";
import { useAuth } from "@/components/auth-context";

type Post = { id: number; title: string; author: { id: number; nickname: string }; category: { id: number; name: string }; commentCount: number; createdAt: string; updatedAt: string };
type PostPage = { content: Post[]; page: number; size: number; totalElements: number; totalPages: number; first: boolean; last: boolean };

export default function MyPostsPage() {
  const {user, loadingUser} = useAuth();
  if (loadingUser) return <main className="p-10 text-center">회원 정보 확인 중…</main>;
  if (!user) return <main className="p-10 text-center">로그인 후 내 게시글을 확인할 수 있어요.</main>;
  return <MyPosts key={user.id} userId={user.id}/>;
}

function MyPosts({userId}:{userId:number}) {
  const [posts, setPosts] = useState<Post[]>([]);
  const [status, setStatus] = useState<"loading" | "ready" | "login" | "error">("loading");
  const [total, setTotal] = useState(0);
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    const signal = controller.signal;
    async function load() {
      try {
        const base = process.env.NEXT_PUBLIC_API_BASE_URL || process.env.NEXT_PUBLIC_AUTH_API_URL;
        if (!base) throw new Error("Missing API URL");
        const token = sessionStorage.getItem("accessToken");
        const all = new Map<number, Post>();
        let page = 0;
        let result: PostPage;
        do {
          const query = new URLSearchParams({ userId: String(userId), page: String(page), size: "10", sort: "createdAt,desc" });
          const response = await fetch(`${base.replace(/\/$/, "")}/api/posts?${query}`, { signal, cache: "no-store" });
          if (!response.ok) throw new Error("Request failed");
          result = (await response.json()).data;
          if (!Array.isArray(result?.content) || result.page !== page || !Number.isInteger(result.totalPages)) throw new Error("Invalid response");
          for (const post of result.content) if (post.author.id === userId) all.set(post.id, post);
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
  }, [retry,userId]);

  return <main className="mx-auto w-full max-w-4xl px-6 py-10">
    <div className="flex items-baseline gap-3">
      <h1 className="text-3xl font-bold text-gray-900">내 게시글</h1>
      {status === "ready" && total > 0 && <span className="text-sm text-gray-500">{total}개</span>}
    </div>
    {status === "loading" && <p role="status" className="mt-8 text-center text-sm text-gray-500">게시글을 불러오는 중입니다.</p>}
    {status === "login" && <p className="mt-8 text-center text-sm text-gray-500">로그인 후 내 게시글을 확인할 수 있어요.</p>}
    {status === "error" && <div role="alert" className="mt-6 flex flex-col items-center gap-3 rounded-xl border border-gray-200 px-4 py-10 text-sm">
      <AlertCircle size={28} className="text-red-500" aria-hidden="true" />
      <p className="font-medium text-gray-900">게시글을 불러오지 못했습니다.</p>
      <button type="button" className="inline-flex items-center gap-2 rounded-md border border-gray-300 px-3 py-2 hover:bg-gray-50" onClick={() => {setStatus("loading");setPosts([]);setRetry(n => n + 1);}}><RefreshCw size={14} aria-hidden="true" />다시 시도</button>
    </div>}
    {status === "ready" && (posts.length === 0 ? <div className="flex flex-col items-center gap-3 py-16 text-sm text-gray-500">
      <FileText size={36} strokeWidth={1.5} className="text-gray-400" aria-hidden="true" />
      <p>작성한 게시글이 없습니다.</p>
    </div> : <ul className="mt-6 divide-y divide-gray-200 border-y border-gray-200">
      {posts.map(post => <li key={post.id}>
        <Link href={`/posts/${post.id}`} className="group flex items-center justify-between gap-3 px-3 py-3 transition-colors hover:bg-gray-50">
          <div className="min-w-0 flex-1">
            <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs">
              <span className="font-medium text-emerald-700">{post.category.name}</span>
              <time className="text-gray-500" dateTime={post.createdAt}>{post.createdAt.slice(0, 10).replaceAll("-", ".")}</time>
            </div>
            <h2 className="mt-1 break-words text-base font-medium text-gray-900 group-hover:text-emerald-700">{post.title}</h2>
          </div>
          <span className="inline-flex shrink-0 items-center gap-1 text-sm text-gray-500" aria-label={`댓글 ${post.commentCount}개`}><MessageCircle size={16} strokeWidth={1.75} aria-hidden="true" />{post.commentCount}</span>
          <ChevronRight size={16} className="shrink-0 text-gray-400" aria-hidden="true" />
        </Link>
      </li>)}
    </ul>)}
  </main>;
}
