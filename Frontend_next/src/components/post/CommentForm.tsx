"use client";

import { useState, type FormEvent } from "react";
import { useAuth } from "@/components/auth-context"; // JUNES 파일: import만 해요
import { createComment } from "@/lib/posts";
import type { PostComment } from "@/types/post";

type CommentFormProps = {
  postId: number;
  onCreated: (comment: PostComment) => void; // 등록되면 부모(상세)가 목록에 붙여요
};

const MAX_LENGTH = 10000; // 백엔드 @Size(max = 10000)와 같게

// 댓글 입력창: 로그인했을 때만 보여요
export default function CommentForm({ postId, onCreated }: CommentFormProps) {
  // 로그인 정보는 헤더와 같은 곳(useAuth)에서 받아요 → 로그인·로그아웃하면 바로 바뀌어요
  const { user, loadingUser } = useAuth();
  const loggedIn = user !== null;
  const [content, setContent] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const value = content.trim();

    // 빈 댓글은 서버에 보내지 않아요
    if (!value) {
      setError("댓글을 입력해 주세요.");
      return;
    }

    setSubmitting(true);
    setError("");
    try {
      const comment = await createComment(postId, value);
      onCreated(comment);
      setContent(""); // 성공하면 입력창 비우기
    } catch (err) {
      setError(err instanceof Error ? err.message : "댓글을 등록하지 못했어요.");
    } finally {
      setSubmitting(false);
    }
  }

  // 로그인 확인 중에는 아무것도 안 보여요 (안내 문구가 깜빡이지 않게)
  if (loadingUser) return null;

  if (!loggedIn) {
    return (
      <p className="mt-4 rounded-xl bg-gray-50 px-5 py-4 text-sm text-gray-500">
        로그인하면 댓글을 남길 수 있어요.
      </p>
    );
  }

  return (
    <form onSubmit={handleSubmit} className="mt-4">
      <textarea
        value={content}
        onChange={(event) => setContent(event.target.value)}
        placeholder="댓글을 입력해 주세요."
        aria-label="댓글 내용"
        aria-invalid={Boolean(error)}
        aria-describedby={error ? "comment-error" : undefined}
        rows={3}
        maxLength={MAX_LENGTH}
        disabled={submitting}
        className="w-full resize-y rounded-xl border border-gray-200 bg-white px-4 py-3 text-sm outline-none focus:border-emerald-500 disabled:bg-gray-50"
      />
      <div className="mt-2 flex items-center justify-between gap-3">
        <p id="comment-error" role="alert" className="text-sm text-red-500">
          {error}
        </p>
        <button
          type="submit"
          disabled={submitting}
          className="shrink-0 rounded-lg bg-emerald-600 px-4 py-2 text-sm font-medium text-white hover:bg-emerald-700 disabled:opacity-50"
        >
          {submitting ? "등록 중..." : "댓글 등록"}
        </button>
      </div>
    </form>
  );
}
