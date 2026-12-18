// 임시저장 수정 화면을 불러오는 동안 표시합니다.
export default function DraftLoading() {
  return (
    <main className="mx-auto w-full max-w-3xl px-6 py-10">
      <p role="status" className="text-center text-gray-500">
        임시저장 글을 불러오는 중입니다.
      </p>
    </main>
  );
}
