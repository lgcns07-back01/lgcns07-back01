"use client";

import { useParams } from "next/navigation";
import { Suspense } from "react";
import PostForm from "@/components/post-form/PostForm";
import DraftLoading from "../loading";

function DraftEditContent() {
  const { draftId } = useParams<{ draftId: string }>();
  const id = Number(draftId);

  if (typeof draftId !== "string" || !/^\d+$/.test(draftId) || !Number.isSafeInteger(id) || id <= 0) {
    return <main className="mx-auto max-w-3xl p-6">올바르지 않은 임시저장 번호입니다.</main>;
  }

  return <PostForm routeDraftId={id} />;
}

export default function DraftEditPage() {
  return (
    <Suspense fallback={<DraftLoading />}>
      <DraftEditContent />
    </Suspense>
  );
}
