"use client";

import { useState } from "react";
import { formatDate } from "@/lib/format";
import { deleteComment, updateComment } from "@/lib/posts";
import type { PostComment } from "@/types/post";

type CommentListProps = {
  comments: PostComment[];
  currentUserId: number | null; // 로그인한 내 id (null = 로그인 안 함)
  onUpdated: (comment: PostComment) => void; // 수정되면 부모(상세)가 목록을 고쳐요
  onDeleted: (commentId: number) => void; // 삭제되면 부모(상세)가 목록에서 빼요
};

const MAX_LENGTH = 10000; // 백엔드 @Size(max = 10000)와 같게

// 게시글 상세 아래의 댓글 목록
export default function CommentList({
  comments,
  currentUserId,
  onUpdated,
  onDeleted,
}: CommentListProps) {
  return (
    <section className="mt-8" aria-labelledby="comment-title">
      <h2 id="comment-title" className="text-lg font-bold text-gray-900">
        댓글 <span className="text-emerald-600">{comments.length}</span>
      </h2>

      {comments.length === 0 ? (
        <p className="mt-4 rounded-xl border border-dashed border-gray-200 py-8 text-center text-sm text-gray-500">
          아직 댓글이 없어요. 첫 댓글을 남겨 보세요.
        </p>
      ) : (
        <ul className="mt-4 flex flex-col gap-3">
          {comments.map((comment) => (
            <CommentItem
              key={comment.id}
              comment={comment}
              isMine={currentUserId === comment.author.id}
              onUpdated={onUpdated}
              onDeleted={onDeleted}
            />
          ))}
        </ul>
      )}
    </section>
  );
}

type CommentItemProps = {
  comment: PostComment;
  isMine: boolean;
  onUpdated: (comment: PostComment) => void;
  onDeleted: (commentId: number) => void;
};

// 댓글 하나: 내 댓글이면 [수정] [삭제] 버튼, 수정 중이면 입력창
function CommentItem({ comment, isMine, onUpdated, onDeleted }: CommentItemProps) {
  const [editing, setEditing] = useState(false);
  const [draft, setDraft] = useState(comment.content); // 수정 중인 글자
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  function startEdit() {
    setDraft(comment.content);
    setError("");
    setEditing(true);
  }

  async function handleSave() {
    const value = draft.trim();
    if (!value) {
      setError("댓글을 입력해 주세요.");
      return;
    }

    setBusy(true);
    setError("");
    try {
      onUpdated(await updateComment(comment.id, value));
      setEditing(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : "댓글을 수정하지 못했어요.");
    } finally {
      setBusy(false);
    }
  }

  async function handleDelete() {
    if (!window.confirm("이 댓글을 삭제할까요?")) return;

    setBusy(true);
    setError("");
    try {
      await deleteComment(comment.id);
      onDeleted(comment.id); // 목록에서 빠지면서 이 컴포넌트도 사라져요
    } catch (err) {
      setError(err instanceof Error ? err.message : "댓글을 삭제하지 못했어요.");
      setBusy(false);
    }
  }

  return (
    <li className="rounded-xl border border-gray-200 bg-white px-5 py-4 shadow-sm">
      {/* 윗줄: 작성자 · 날짜 (+ 내 댓글이면 버튼) */}
      <div className="flex items-center justify-between gap-3">
        <p className="text-sm text-gray-500">
          <span className="font-medium text-gray-700">{comment.author.nickname}</span>
          {" · "}
          {formatDate(comment.createdAt)}
          {/* 수정된 댓글이면 표시 (초 단위까지만 비교: 등록 때 두 시각이 아주 조금 다를 수 있어서) */}
          {comment.updatedAt?.slice(0, 19) !== comment.createdAt.slice(0, 19) && " (수정됨)"}
        </p>

        {isMine && !editing && (
          <div className="flex shrink-0 gap-3 text-sm">
            <button
              type="button"
              onClick={startEdit}
              disabled={busy}
              className="text-gray-500 hover:text-emerald-700 disabled:opacity-50"
            >
              수정
            </button>
            <button
              type="button"
              onClick={handleDelete}
              disabled={busy}
              className="text-gray-500 hover:text-red-600 disabled:opacity-50"
            >
              {busy ? "삭제 중..." : "삭제"}
            </button>
          </div>
        )}
      </div>

      {editing ? (
        <div className="mt-2">
          <textarea
            value={draft}
            onChange={(event) => setDraft(event.target.value)}
            aria-label="댓글 수정"
            rows={3}
            maxLength={MAX_LENGTH}
            disabled={busy}
            className="w-full resize-y rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-emerald-500 disabled:bg-gray-50"
          />
          <div className="mt-2 flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setEditing(false)}
              disabled={busy}
              className="rounded-lg px-3 py-1.5 text-sm text-gray-600 hover:bg-gray-100"
            >
              취소
            </button>
            <button
              type="button"
              onClick={handleSave}
              disabled={busy}
              className="rounded-lg bg-emerald-600 px-3 py-1.5 text-sm font-medium text-white hover:bg-emerald-700 disabled:opacity-50"
            >
              {busy ? "저장 중..." : "저장"}
            </button>
          </div>
        </div>
      ) : (
        // 댓글 내용: 줄바꿈은 그대로 보여주기
        <p className="mt-2 whitespace-pre-wrap break-words text-gray-800">
          {comment.content}
        </p>
      )}

      {error && (
        <p role="alert" className="mt-2 text-sm text-red-500">
          {error}
        </p>
      )}
    </li>
  );
}
