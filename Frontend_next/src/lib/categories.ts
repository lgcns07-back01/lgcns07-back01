import type { Category } from "@/types/post";

const API_URL =
  process.env.NEXT_PUBLIC_API_BASE_URL || "http://localhost:8080";

// 카테고리 목록 가져오기 (GET /api/categories → { data: [{ id, name }] })
// 목록 필터(최동하)와 작성 폼(JUNES)이 같이 import해서 써요. 모양을 바꾸지 않기!
export async function getCategories(signal?: AbortSignal): Promise<Category[]> {
  const response = await fetch(`${API_URL}/api/categories`, { signal });
  const result = await response.json().catch(() => null);

  if (!response.ok) {
    throw new Error(result?.message ?? "카테고리를 불러오지 못했어요.");
  }

  if (!Array.isArray(result?.data)) {
    throw new Error("서버 응답을 확인하지 못했어요.");
  }

  return result.data;
}
