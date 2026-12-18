"use client";

import { useEffect, useState, type MouseEvent } from "react";
import Link from "next/link";
import { UserRound } from "lucide-react";
import { useParams, useRouter } from "next/navigation";
import CommentForm from "@/components/post/CommentForm";
import CommentList from "@/components/post/CommentList";
import MarkdownViewer from "@/components/post/MarkdownViewer";
import PostOwnerActions from "@/components/post/PostOwnerActions";
import { PostAiSummary } from "@/components/post-ai-summary";
import { formatDate } from "@/lib/format";
import { getListUrl, getPost } from "@/lib/posts";
import { useAuth } from "@/components/auth-context"; // JUNES 파일: import만 해요
import { publishPostOwnership } from "@/components/floating-chat"; // JUNES 파일: import만 해요
import type { PostComment, PostDetail } from "@/types/post";

export default function PostDetailPage() {
  const params = useParams<{ id: string }>();
  const router = useRouter();
  const [post, setPost] = useState<PostDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  // 로그인 정보는 헤더와 같은 곳(useAuth)에서 받아요.
  // 그래서 이 화면에서 로그인·로그아웃해도 새로고침 없이 버튼이 바로 바뀌어요.
  const { user } = useAuth();
  const currentUserId = user?.id ?? null; // null = 로그인 안 함
  const isOwner = post !== null && currentUserId === post.author.id;

  // 게시글 상세 가져오기
  useEffect(() => {
    const controller = new AbortController();

    async function loadPost() {
      setLoading(true);
      setError("");
      setPost(null);

      try {
        // 오류 처리(백엔드 message, 서버 연결 실패)는 lib/posts.ts가 해요
        setPost(await getPost(params.id, controller.signal));
      } catch (err) {
        if (controller.signal.aborted) return;
        setError(err instanceof Error ? err.message : "게시글을 불러오지 못했어요.");
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      }
    }

    loadPost();

    return () => controller.abort();
  }, [params.id]);

  // AI 챗봇에게 "지금 보는 글이 내 글인지" 알려줘요.
  // 내 글이면 챗봇에 [게시글 수정] 버튼이 생겨요.
  // 챗봇(FloatingChat)은 이 화면보다 늦게 준비될 수 있어서, setTimeout으로 한 박자 늦게 보내요.
  const postId = post?.id ?? null;
  useEffect(() => {
    if (postId === null) return;
    const timer = setTimeout(() => publishPostOwnership(postId, isOwner), 0);
    return () => clearTimeout(timer);
  }, [postId, isOwner]);

  // "← 목록으로": 보던 검색 조건(주소) 그대로 돌아가요
  function goToList(event: MouseEvent<HTMLAnchorElement>) {
    const url = getListUrl();
    // 기본 목록이거나 Ctrl·Shift 클릭(새 탭)이면 링크 기본 동작대로
    if (url === "/posts" || event.ctrlKey || event.metaKey || event.shiftKey) return;
    event.preventDefault();
    router.push(url);
  }

  // 댓글이 바뀌면 다시 조회하지 않고 화면의 목록만 고쳐요
  function handleCommentCreated(comment: PostComment) {
    setPost((prev) =>
      prev
        ? {
            ...prev,
            comments: [...(prev.comments ?? []), comment],
            commentCount: prev.commentCount + 1,
          }
        : prev
    );
  }

  function handleCommentUpdated(updated: PostComment) {
    setPost((prev) =>
      prev
        ? {
            ...prev,
            comments: prev.comments.map((comment) =>
              comment.id === updated.id ? updated : comment
            ),
          }
        : prev
    );
  }

  function handleCommentDeleted(commentId: number) {
    setPost((prev) =>
      prev
        ? {
            ...prev,
            comments: prev.comments.filter((comment) => comment.id !== commentId),
            commentCount: prev.commentCount - 1,
          }
        : prev
    );
  }

  if (loading || error || !post) {
    return (
      <main className="mx-auto w-full max-w-[55.2rem] px-6 py-10 text-center">
        <p className="text-gray-500">
          {loading
            ? "게시글을 불러오는 중..."
            : error || "게시글을 찾을 수 없어요."}
        </p>
        <Link
          href="/posts"
          onClick={goToList}
          className="mt-4 inline-block text-emerald-700 hover:underline"
        >
          ← 목록으로
        </Link>
      </main>
    );
  }

  return (
    <main className="mx-auto w-full max-w-[55.2rem] px-6 py-10">
      <Link
        href="/posts"
        onClick={goToList}
        className="text-sm text-gray-500 hover:text-emerald-700"
      >
        ← 목록으로
      </Link>

      <article className="mt-6 rounded-xl border border-gray-200 bg-white p-8 shadow-sm">
        {/* 윗줄: 카테고리 + (내 글이면) 수정·삭제 버튼 */}
        <div className="flex items-start justify-between gap-4">
          <span className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-medium text-emerald-700">
            {post.category.name}
          </span>
          {isOwner && <PostOwnerActions postId={post.id} />}
        </div>

        <h1 className="mt-3 text-3xl font-bold text-gray-900">
          {post.title}
        </h1>

        <div className="mt-3 flex flex-wrap items-center justify-between gap-3">
          <p className="min-w-0 text-sm text-gray-500">
            <span className="inline-flex items-center gap-1 align-middle font-medium text-gray-700">
              <UserRound size={14} strokeWidth={1.75} aria-hidden="true" />
              {post.author.nickname}
            </span>
            {" · "}
            {formatDate(post.createdAt)}
          </p>
          <PostAiSummary key={post.id} postId={post.id} />
        </div>

        <div className="mt-8 border-t border-gray-100 pt-8">
          <MarkdownViewer content={post.content} />
        </div>
      </article>

      <CommentList
        comments={post.comments ?? []}
        currentUserId={currentUserId}
        onUpdated={handleCommentUpdated}
        onDeleted={handleCommentDeleted}
      />
      <CommentForm postId={post.id} onCreated={handleCommentCreated} />
    </main>
  );
}
