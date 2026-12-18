import { ApiError, badResponse, editRequest, positiveId } from "./edit-api";
import type { PageResponse } from "@/types/api";
import type { PostComment, PostDetail, PostSummary, PostRequest, PostUpdateRequest, PostIdResponse } from "@/types/post";

const API_URL =
  process.env.NEXT_PUBLIC_API_BASE_URL || "http://localhost:8080";

type RequestOptions = {
  method?: string;
  body?: unknown;
  auth?: boolean; // true면 로그인 토큰을 붙여요
  signal?: AbortSignal;
};

// 게시글·댓글 요청을 한 곳에서 처리해요.
// 성공: { data } → data만 돌려주기 / 실패: { code, message, errors } → 백엔드 message로 에러
// TODO: JUNES의 lib/api.ts가 머지되면 이 함수 대신 api.ts를 써요.
async function request(path: string, { method = "GET", body, auth = false, signal }: RequestOptions = {}) {
  const headers: Record<string, string> = {};

  if (auth) {
    const token = sessionStorage.getItem("accessToken");
    if (!token) {
      throw new Error("로그인이 필요합니다.");
    }
    headers.Authorization = `Bearer ${token}`;
  }
  if (body !== undefined) {
    headers["Content-Type"] = "application/json";
  }

  let response: Response;
  try {
    response = await fetch(`${API_URL}/api${path}`, {
      method,
      cache: "no-store",
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      signal,
    });
  } catch (err) {
    // 요청을 취소한 경우는 그대로 넘겨요 (화면에서 무시)
    if (signal?.aborted) throw err;
    // fetch 자체가 실패(서버 꺼짐 등)
    throw new Error("서버에 연결하지 못했어요. 잠시 후 다시 시도해 주세요.");
  }

  // 204(삭제 성공)는 본문이 없어서 null이 돼요
  const result = await response.json().catch(() => null);

  if (!response.ok) {
    // 입력값 오류(400)면 errors에 칸별 메시지가 있어요. 예) { content: "댓글을 입력해 주세요." }
    const fieldMessage = result?.errors
      ? Object.values(result.errors as Record<string, string>)[0]
      : undefined;
    // 팀 약속: 에러는 백엔드 기준 → 백엔드 message를 그대로 보여주기
    throw new ApiError(fieldMessage ?? result?.message ?? "요청을 처리하지 못했어요.", response.status, result?.code, result?.errors, result?.message);
  }

  return result?.data;
}

// ───────── 게시글 ─────────

export type PostSearch = {
  page: number; // 0부터
  size: number;
  categoryId?: number | null; // 없으면 전체
  keyword?: string; // 없으면 검색 안 함
};

// 게시글 목록: GET /api/posts?page=0&size=10&sort=createdAt,desc&categoryId=2&keyword=jpa
export async function getPosts(
  { page, size, categoryId, keyword }: PostSearch,
  signal?: AbortSignal
): Promise<PageResponse<PostSummary>> {
  // 값이 있는 조건만 주소에 붙여요
  const query = new URLSearchParams({
    page: String(page),
    size: String(size),
    sort: "createdAt,desc",
  });
  if (categoryId != null) query.set("categoryId", String(categoryId));
  if (keyword) query.set("keyword", keyword);

  const data = await request(`/posts?${query}`, { signal });
  if (!Array.isArray(data?.content)) {
    throw new Error("서버 응답을 확인하지 못했어요.");
  }
  return data;
}

// 게시글 상세: GET /api/posts/{postId}
export async function getPost(postId: string | number, signal?: AbortSignal): Promise<PostDetail> {
  const data = await request(`/posts/${postId}`, { signal });
  if (!data?.id) {
    throw new Error("서버 응답을 확인하지 못했어요.");
  }
  return data;
}

// 게시글 삭제: DELETE /api/posts/{postId} → 204 (본문 없음)
export async function deletePost(postId: number): Promise<void> {
  await request(`/posts/${postId}`, { method: "DELETE", auth: true });
}

// ───────── 댓글 ─────────

// 댓글 등록: POST /api/posts/{postId}/comments → 등록된 댓글
export async function createComment(postId: number, content: string): Promise<PostComment> {
  const comment = await request(`/posts/${postId}/comments`, {
    method: "POST",
    body: { content },
    auth: true,
  });
  if (!comment?.id) {
    throw new Error("서버 응답을 확인하지 못했어요.");
  }
  return comment;
}

// 댓글 수정: PUT /api/comments/{commentId} → 수정된 댓글
export async function updateComment(commentId: number, content: string): Promise<PostComment> {
  const comment = await request(`/comments/${commentId}`, {
    method: "PUT",
    body: { content },
    auth: true,
  });
  if (!comment?.id) {
    throw new Error("서버 응답을 확인하지 못했어요.");
  }
  return comment;
}

// 댓글 삭제: DELETE /api/comments/{commentId} → 204 (본문 없음)
export async function deleteComment(commentId: number): Promise<void> {
  await request(`/comments/${commentId}`, { method: "DELETE", auth: true });
}

// 마지막으로 본 목록 주소 기억하기 (검색어·카테고리·페이지 포함)
// 상세에서 "← 목록으로"를 누르면 보던 조건 그대로 돌아가요.
const LIST_URL_KEY = "posts:listUrl";

export function rememberListUrl(url: string) {
  sessionStorage.setItem(LIST_URL_KEY, url);
}

export function getListUrl() {
  const url = sessionStorage.getItem(LIST_URL_KEY);
  // 우리 목록 주소일 때만 써요 (이상한 값이면 기본 목록)
  return url && (url === "/posts" || url.startsWith("/posts?")) ? url : "/posts";
}

// 편집 시작 응답의 postVersion을 직접 수정의 version으로 보냅니다.
export async function createPost(body: PostRequest): Promise<PostIdResponse> {
  const data = await editRequest<PostIdResponse>("/posts", "POST", body);
  if (!positiveId(data?.id)) throw badResponse();
  return data;
}
export async function updatePost(postId: number, body: PostUpdateRequest): Promise<PostIdResponse> {
  const data = await editRequest<PostIdResponse>(`/posts/${postId}`, "PUT", body);
  if (data?.id !== postId) throw badResponse();
  return data;
}
