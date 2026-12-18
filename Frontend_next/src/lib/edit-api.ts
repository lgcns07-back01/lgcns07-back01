export class ApiError extends Error {
  constructor(
    message: string,
    public readonly status: number | null = null,
    public readonly code?: string,
    public readonly errors?: unknown,
    public readonly backendMessage?: string,
  ) { super(message); this.name = "ApiError"; }
}

// A connection failure, 5xx, or malformed success may have committed a mutation.
export function isUncertain(error: unknown) {
  return !(error instanceof ApiError) || error.status === null || error.status >= 500;
}
export const positiveId = (v: unknown): v is number => typeof v === "number" && Number.isSafeInteger(v) && v > 0;
export const validVersion = (v: unknown): v is number => typeof v === "number" && Number.isSafeInteger(v) && v >= 0;
export const validRequestId = (v: unknown): v is string => typeof v === "string" && /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(v);
export const validBaseTime = (v: unknown): v is string => typeof v === "string" && /^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d(?:\.\d{1,6})?$/.test(v);
export const validExpiry = (v: unknown): v is string => typeof v === "string" && /Z$/.test(v) && Number.isFinite(Date.parse(v));
export const badResponse = () => new ApiError("서버 처리 결과를 확인하지 못했습니다.");

export async function editRequest<T>(path: string, method = "GET", body?: unknown, signal?: AbortSignal): Promise<T> {
  const base = process.env.NEXT_PUBLIC_API_BASE_URL || process.env.NEXT_PUBLIC_AUTH_API_URL;
  const token = sessionStorage.getItem("accessToken");
  if (!token) throw new ApiError("로그인이 필요합니다.", 401, "AUTH_001");
  if (!base) throw new ApiError("API 서버 주소를 설정해 주세요.", 400);
  const isAiChat = path === "/ai/chat" && method === "POST";
  const timeout = AbortSignal.timeout(isAiChat ? 180000 : method === "GET" ? 30000 : 60000);
  let response: Response;
  try {
    response = await fetch(`${base.replace(/\/$/, "")}/api${path}`, {
      method, cache: "no-store",
      signal: signal ? AbortSignal.any([signal, timeout]) : timeout,
      headers: { Authorization: `Bearer ${token}`, ...(body !== undefined ? {"Content-Type":"application/json"} : {}) },
      ...(body !== undefined ? {body: JSON.stringify(body)} : {}),
    });
  } catch (error) {
    if (signal?.aborted) throw error;
    throw new ApiError(isAiChat && timeout.aborted
      ? "AI 응답 시간이 초과되었습니다. 잠시 후 다시 시도해 주세요."
      : "서버에 연결하지 못했거나 응답 시간이 초과되었습니다.");
  }
  if (sessionStorage.getItem("accessToken") !== token) throw new ApiError("로그인 상태가 변경되었습니다.", 401, "AUTH_001");
  if (response.status === 204) return undefined as T;
  const result = await response.json().catch(() => null);
  if (!response.ok) {
    const fields = result?.errors && typeof result.errors === "object" ? Object.values(result.errors).find(v => typeof v === "string") : undefined;
    throw new ApiError(typeof fields === "string" ? fields : result?.message || `요청 실패 (${response.status})`, response.status, result?.code, result?.errors, result?.message);
  }
  if (!result || !("data" in result) || result.data == null) throw badResponse();
  return result.data as T;
}
