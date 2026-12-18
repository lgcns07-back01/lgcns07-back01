"use client";
import { useParams } from "next/navigation";
import { Suspense } from "react";
import PostForm from "@/components/post-form/PostForm";
export default function DraftEditPage() {
  const {draftId} = useParams<{draftId: string}>();
  if (!/^\d+$/.test(draftId) || !Number.isSafeInteger(Number(draftId)) || Number(draftId) <= 0) return <main className="mx-auto max-w-3xl p-6">올바르지 않은 임시저장 번호입니다.</main>;
  return <Suspense fallback={<main className="p-6">임시저장 글을 불러오는 중입니다.</main>}><PostForm routeDraftId={Number(draftId)}/></Suspense>;
}
