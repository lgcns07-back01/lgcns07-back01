import Link from "next/link";
import type { PostSummary } from "@/types/post";

// "2026-12-15T13:00:00" → "2026년 12월 15일"
function formatDate(value: string) {
  const [year, month, day] = value.slice(0, 10).split("-");
  return `${year}년 ${Number(month)}월 ${Number(day)}일`;
}

// 게시글 목록의 카드 하나
export default function PostCard({ post }: { post: PostSummary }) {
  return (
    <Link
      href={`/posts/${post.id}`}
      className="block rounded-xl border border-gray-200 bg-white px-6 py-4 shadow-sm transition hover:border-emerald-300 hover:shadow-md"
    >
      {/* 윗줄: 카테고리 + 제목 */}
      <div className="flex items-center gap-3">
        <span className="shrink-0 rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-medium text-emerald-700">
          {post.categoryName}
        </span>
        <h2 className="truncate text-lg font-bold text-gray-900">{post.title}</h2>
      </div>

      {/* 아랫줄: 작성자 · 날짜 */}
      <p className="mt-2 text-sm text-gray-500">
        <span className="font-medium text-gray-700">{post.nickname}</span>
        {" · "}
        {formatDate(post.createdAt)}
      </p>
    </Link> 
  );
}