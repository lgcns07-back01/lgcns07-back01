"use client";
import { useParams } from "next/navigation";
import { Suspense } from "react";
import PostForm from "@/components/post-form/PostForm";
export default function EditPostPage() {
  const {id} = useParams<{id: string}>();
  if (!/^\d+$/.test(id) || !Number.isSafeInteger(Number(id)) || Number(id) <= 0) return <main className="mx-auto max-w-3xl p-6">올바르지 않은 게시글 번호입니다.</main>;
  return <Suspense fallback={<main className="p-6">편집 정보를 불러오는 중입니다.</main>}><PostForm postId={Number(id)}/></Suspense>;
}
