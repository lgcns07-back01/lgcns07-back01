type PaginationProps = {
  currentPage: number; // 지금 페이지 (0부터)
  totalPages: number; 
  onChange: (page: number) => void; // 버튼을 누르면 부를 함수
};

// 페이지 번호:  ‹ 이전  1  2  다음 ›
export default function Pagination({ currentPage, totalPages, onChange }: PaginationProps) {
  // 1페이지뿐이면 버튼을 안 보여줌
  if (totalPages <= 1) return null;

  // [0, 1, 2, ...] 페이지 번호 배열 만들기
  const pages = Array.from({ length: totalPages }, (_, i) => i);

  return (
    <nav className="mt-10 flex items-center justify-center gap-2" aria-label="페이지 이동">
      <button
        type="button"
        onClick={() => onChange(currentPage - 1)}
        disabled={currentPage === 0}
        className="rounded-lg px-3 py-2 text-sm text-gray-600 hover:bg-gray-100 disabled:opacity-40"
      >
        ‹ 이전
      </button>

      {pages.map((page) => (
        <button
          key={page}
          type="button"
          onClick={() => onChange(page)}
          aria-current={page === currentPage ? "page" : undefined}
          className={
            page === currentPage
              ? "h-9 w-9 rounded-lg bg-emerald-600 text-sm font-medium text-white"
              : "h-9 w-9 rounded-lg text-sm text-gray-600 hover:bg-gray-100"
          }
        >
          {page + 1}
        </button>
      ))}

      <button
        type="button"
        onClick={() => onChange(currentPage + 1)}
        disabled={currentPage === totalPages - 1}
        className="rounded-lg px-3 py-2 text-sm text-gray-600 hover:bg-gray-100 disabled:opacity-40"
      >
        다음 ›
      </button>
    </nav>
  );
}