"use client";

import { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { deletePost, getListUrl } from "@/lib/posts";

// "내 글이면" 보이는 [수정] [삭제] 버튼
// 내 글인지는 상세 페이지가 비교해서, 내 글일 때만 이 컴포넌트를 그려요.
// (버튼을 숨겨도 백엔드가 한 번 더 검사해요: POST_001)
export default function PostOwnerActions({ postId }: { postId: number }) {
  const router = useRouter();
  const [deleting, setDeleting] = useState(false);
  const [error, setError] = useState("");

  async function handleDelete() {
    if (!window.confirm("이 게시글을 삭제할까요? 삭제하면 되돌릴 수 없어요.")) return;

    setDeleting(true);
    setError("");
    try {
      await deletePost(postId);
      router.push(getListUrl()); // 삭제되면 보던 목록으로
    } catch (err) {
      setError(err instanceof Error ? err.message : "게시글을 삭제하지 못했어요.");
      setDeleting(false);
    }
  }

  return (
    <div className="flex flex-col items-end gap-1">
      <div className="flex gap-2">
        {/* 수정은 JUNES 화면으로 "이동만" 해요 */}
        <Link
          href={`/posts/${postId}/edit`}
          className="rounded-lg border border-gray-200 px-3 py-1.5 text-sm text-gray-600 hover:border-emerald-300 hover:text-emerald-700"
        >
          수정
        </Link>
        <button
          type="button"
          onClick={handleDelete}
          disabled={deleting}
          className="rounded-lg border border-red-200 px-3 py-1.5 text-sm text-red-600 hover:bg-red-50 disabled:opacity-50"
        >
          {deleting ? "삭제 중..." : "삭제"}
        </button>
      </div>
      {error && (
        <p role="alert" className="text-sm text-red-500">
          {error}
        </p>
      )}
    </div>
  );
}
