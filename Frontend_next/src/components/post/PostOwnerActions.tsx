"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { deletePost } from "@/lib/posts";
import { getCurrentUser } from "@/lib/signup"; // JUNES 파일: import만 해요

type PostOwnerActionsProps = {
  postId: number;
  authorId: number; // 게시글 작성자 id
};

// "내 글이면" 보이는 [수정] [삭제] 버튼
export default function PostOwnerActions({ postId, authorId }: PostOwnerActionsProps) {
  const router = useRouter();
  const [isMine, setIsMine] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [error, setError] = useState("");

  // 로그인했으면 내 정보(/api/user/me)를 가져와서 작성자 id와 비교해요
  useEffect(() => {
    if (!sessionStorage.getItem("accessToken")) return;

    const controller = new AbortController();
    getCurrentUser(controller.signal)
      .then((user) => setIsMine(user.id === authorId))
      .catch(() => setIsMine(false)); // 확인 못 하면 버튼을 숨겨요
    return () => controller.abort();
  }, [authorId]);

  async function handleDelete() {
    if (!window.confirm("이 게시글을 삭제할까요? 삭제하면 되돌릴 수 없어요.")) return;

    setDeleting(true);
    setError("");
    try {
      await deletePost(postId);
      router.push("/posts"); // 삭제되면 목록으로
    } catch (err) {
      setError(err instanceof Error ? err.message : "게시글을 삭제하지 못했어요.");
      setDeleting(false);
    }
  }

  // 내 글이 아니면 아무것도 안 보여요 (버튼을 숨겨도 백엔드가 한 번 더 검사해요: POST_001)
  if (!isMine) return null;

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
