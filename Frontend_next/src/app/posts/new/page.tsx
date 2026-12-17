import { Suspense } from "react";
import PostForm from "@/components/post-form/PostForm";

export default function NewPostPage() {
  return (
    <Suspense fallback={<main className="mx-auto max-w-3xl p-6">작성 화면을 불러오는 중입니다.</main>}>
      <PostForm />
    </Suspense>
  );
}
