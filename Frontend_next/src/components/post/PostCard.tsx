import Link from "next/link";
import { UserRound } from "lucide-react";
import { formatDate } from "@/lib/format";
import type { PostSummary } from "@/types/post";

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
          {post.category.name}
        </span>
        <h2 className="truncate text-lg font-bold text-gray-900">{post.title}</h2>
      </div>

      {/* 아랫줄: 작성자 · 날짜 · 댓글 수 */}
      <p className="mt-2 text-sm text-gray-500">
        <span className="inline-flex items-center gap-1 align-middle font-medium text-gray-700"><UserRound size={14} strokeWidth={1.75} aria-hidden="true" />{post.author.nickname}</span>
        {" · "}
        {formatDate(post.createdAt)}
        {" · "}
        댓글 {post.commentCount}
      </p>
    </Link>
  );
}