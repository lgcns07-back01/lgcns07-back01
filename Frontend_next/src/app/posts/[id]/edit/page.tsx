"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { Suspense, useEffect, useState } from "react";
import { useAuth } from "@/components/auth-context";
import PostForm from "@/components/post-form/PostForm";
import { getPost } from "@/lib/posts";
import type { PostDetail } from "@/types/post";

export default function EditPostPage() {
  const { id } = useParams<{ id: string }>();
  const { user, loadingUser } = useAuth();
  const postId = Number(id);
  if (loadingUser) return <main className="mx-auto max-w-3xl p-6" role="status">회원 정보를 확인하는 중입니다.</main>;
  if (!user) return <main className="mx-auto max-w-3xl p-6">로그인 후 게시글을 수정할 수 있습니다. <Link href="/">홈으로 이동</Link></main>;
  if (!/^\d+$/.test(id) || !Number.isSafeInteger(postId) || postId <= 0) return <main className="mx-auto max-w-3xl p-6">올바르지 않은 게시글 번호입니다.</main>;
  return <EditPostContent key={`${user.id}:${postId}`} postId={postId} userId={user.id} />;
}

function EditPostContent({ postId, userId }: { postId: number; userId: number }) {
  const [post, setPost] = useState<PostDetail | null>(null);
  const [error, setError] = useState("");
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    getPost(postId, controller.signal).then(data => {
      if (!controller.signal.aborted) setPost(data);
    }).catch(err => {
      if (!controller.signal.aborted) setError(err instanceof Error ? err.message : "게시글을 불러오지 못했습니다.");
    });
    return () => controller.abort();
  }, [postId, retry]);
  if (error) return <main className="mx-auto max-w-3xl p-6"><p role="alert">{error}</p><button type="button" onClick={() => { setError(""); setRetry(n => n + 1); }}>다시 시도</button> · <Link href="/posts">목록으로</Link></main>;
  if (!post) return <main className="mx-auto max-w-3xl p-6" role="status">게시글을 불러오는 중입니다.</main>;
  if (post.author?.id !== userId) return <main className="mx-auto max-w-3xl p-6"><p role="alert">본인이 작성한 글만 수정할 수 있습니다.</p><Link href={`/posts/${postId}`}>게시글로 돌아가기</Link></main>;
  return <Suspense fallback={null}><PostForm basePostUpdatedAt={post.updatedAt} postId={postId} initialValues={{ title: post.title, categoryId: post.category.id, content: post.content }} /></Suspense>;
}
