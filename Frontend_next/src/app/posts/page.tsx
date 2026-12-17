"use client";

import { Suspense, useEffect, useState } from "react";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import Pagination from "@/components/post/Pagination";
import PostCard from "@/components/post/PostCard";
import PostFilter from "@/components/post/PostFilter";
import { getPosts, rememberListUrl } from "@/lib/posts";
import type { PostSummary } from "@/types/post";
import type { PageResponse } from "@/types/api";

const PAGE_SIZE = 10;

// 주소의 숫자 값 읽기: 1 이상의 정수가 아니면 null
function readPositiveInt(value: string | null) {
  if (!value || !/^\d+$/.test(value)) return null;
  const number = Number(value);
  return number >= 1 ? number : null;
}

// useSearchParams를 쓰는 화면은 Suspense로 감싸야 해요 (Next 권장)
export default function PostListPage() {
  return (
    <Suspense
      fallback={
        <p className="mt-16 text-center text-gray-500">
          게시글을 불러오는 중...
        </p>
      }
    >
      <PostList />
    </Suspense>
  );
}

function PostList() {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();

  // 검색 조건은 주소에서 읽어요: /posts?keyword=jpa&categoryId=2&page=2
  // 그래서 헤더 검색으로 들어와도, 상세에서 뒤로 와도 조건이 그대로예요.
  // 주소의 page는 사람이 보는 번호(1부터), 백엔드 page는 0부터예요.
  const page = (readPositiveInt(searchParams.get("page")) ?? 1) - 1;
  const categoryId = readPositiveInt(searchParams.get("categoryId")); // null = 전체
  const keyword = searchParams.get("keyword")?.trim() ?? ""; // "" = 검색 안 함

  const [postPage, setPostPage] =
    useState<PageResponse<PostSummary> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  // 지금 목록 주소를 기억해 둬요 → 상세의 "← 목록으로"가 여기로 돌아와요
  const queryString = searchParams.toString();
  useEffect(() => {
    rememberListUrl(queryString ? `${pathname}?${queryString}` : pathname);
  }, [pathname, queryString]);

  useEffect(() => {
    const controller = new AbortController();

    async function loadPosts() {
      setLoading(true);
      setError("");

      try {
        // 주소 만들기·오류 처리는 lib/posts.ts가 해요
        const data = await getPosts(
          { page, size: PAGE_SIZE, categoryId, keyword },
          controller.signal
        );
        setPostPage(data);
      } catch (err) {
        if (controller.signal.aborted) return;
        setError(err instanceof Error ? err.message : "게시글을 불러오지 못했어요.");
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      }
    }

    loadPosts();

    return () => controller.abort();
  }, [page, categoryId, keyword]);

  const posts = postPage?.content ?? [];
  const filtering = categoryId !== null || keyword !== "";

  // 조건을 바꾸면 주소만 바꿔요. 주소가 바뀌면 위 useEffect가 다시 조회해요.
  // 값이 없는 조건은 주소에서 빼요. (전체·검색 안 함·1페이지)
  function moveTo(next: {
    page: number;
    categoryId: number | null;
    keyword: string;
  }) {
    const query = new URLSearchParams();
    if (next.keyword) query.set("keyword", next.keyword);
    if (next.categoryId !== null) {
      query.set("categoryId", String(next.categoryId));
    }
    if (next.page > 0) query.set("page", String(next.page + 1));

    const queryString = query.toString();
    router.push(queryString ? `${pathname}?${queryString}` : pathname);
  }

  // 카테고리·검색어가 바뀌면 1페이지부터 다시 보여줘요
  function handleCategoryChange(nextCategoryId: number | null) {
    moveTo({ page: 0, categoryId: nextCategoryId, keyword });
  }

  function handleSearch(nextKeyword: string) {
    moveTo({ page: 0, categoryId, keyword: nextKeyword });
  }

  function handlePageChange(nextPage: number) {
    moveTo({ page: nextPage, categoryId, keyword });
  }

  return (
    <main className="mx-auto w-full max-w-5xl px-6 py-10">
      <h1 className="text-3xl font-bold text-gray-900">
        게시글 목록
      </h1>

      <PostFilter
        categoryId={categoryId}
        keyword={keyword}
        onCategoryChange={handleCategoryChange}
        onSearch={handleSearch}
      />

      {/* 검색·카테고리 조건이 있으면: 결과 개수 + 조건 지우기 */}
      {filtering && !loading && !error && postPage && (
        <div className="mt-6 flex items-center gap-3 text-sm text-gray-600">
          <p>
            {keyword && (
              <span className="font-medium text-gray-900">
                &ldquo;{keyword}&rdquo;{" "}
              </span>
            )}
            검색 결과 {postPage.totalElements}개
          </p>
          <button
            type="button"
            onClick={() => moveTo({ page: 0, categoryId: null, keyword: "" })}
            className="text-emerald-700 hover:underline"
          >
            조건 지우기
          </button>
        </div>
      )}

      {loading ? (
        <p className="mt-16 text-center text-gray-500">
          게시글을 불러오는 중...
        </p>
      ) : error ? (
        <p className="mt-16 text-center text-red-500">
          {error}
        </p>
      ) : posts.length === 0 ? (
        <p className="mt-16 text-center text-gray-500">
          {filtering
            ? "조건에 맞는 게시글이 없어요."
            : "아직 등록된 게시글이 없어요."}
        </p>
      ) : (
        <ul className="mt-8 flex flex-col gap-3">
          {posts.map((post) => (
            <li key={post.id}>
              <PostCard post={post} />
            </li>
          ))}
        </ul>
      )}

      {!loading && !error && postPage && (
        <Pagination
          currentPage={postPage.page}
          totalPages={postPage.totalPages}
          onChange={handlePageChange}
        />
      )}
    </main>
  );
}
