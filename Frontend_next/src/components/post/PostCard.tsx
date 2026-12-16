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
      className="flex h-full flex-col rounded-xl border border-gray-200 bg-white shadow-sm transition hover:-translate-y-1 hover:shadow-md"
    >
      {/* 위: 카테고리, 제목, 날짜 */}
      <div className="flex flex-1 flex-col gap-2 p-5">
        <span className="w-fit rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-medium text-emerald-700">
          {post.categoryName}
        </span>
        <h2 className="line-clamp-2 text-lg font-bold text-gray-900">{post.title}</h2>
        <p className="mt-auto pt-3 text-xs text-gray-400">{formatDate(post.createdAt)}</p>
      </div>

      {/* 아래: 작성자 */}
      <div className="border-t border-gray-100 px-5 py-3 text-sm text-gray-600">
        by <span className="font-medium text-gray-900">{post.nickname}</span>
      </div>
    </Link>
  );
}