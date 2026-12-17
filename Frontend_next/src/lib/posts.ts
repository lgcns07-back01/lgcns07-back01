import type { PostComment } from "@/types/post";

const API_URL =
  process.env.NEXT_PUBLIC_API_BASE_URL || "http://localhost:8080";

// 로그인이 필요한 요청 (토큰을 Authorization 헤더에 붙여요)
// TODO: JUNES의 lib/api.ts가 머지되면 이 함수 대신 api.ts를 써요.
async function authRequest(path: string, method: string, body?: unknown) {
  const token = sessionStorage.getItem("accessToken");
  if (!token) {
    throw new Error("로그인이 필요합니다.");
  }

  let response: Response;
  try {
    response = await fetch(`${API_URL}/api${path}`, {
      method,
      headers: {
        Authorization: `Bearer ${token}`,
        ...(body === undefined ? {} : { "Content-Type": "application/json" }),
      },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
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
    throw new Error(fieldMessage ?? result?.message ?? "요청을 처리하지 못했어요.");
  }

  return result?.data;
}

// 댓글 등록: POST /api/posts/{postId}/comments → 등록된 댓글 하나
export async function createComment(
  postId: number,
  content: string
): Promise<PostComment> {
  const comment = await authRequest(`/posts/${postId}/comments`, "POST", {
    content,
  });

  if (!comment?.id) {
    throw new Error("서버 응답을 확인하지 못했어요.");
  }

  return comment;
}

// 게시글 삭제: DELETE /api/posts/{postId} → 204 (본문 없음)
export async function deletePost(postId: number): Promise<void> {
  await authRequest(`/posts/${postId}`, "DELETE");
}
