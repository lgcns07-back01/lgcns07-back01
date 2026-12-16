export type ChatSource = { source: string; tech: string; version: string };
export type ChatDraft = { postId: number; title: string; content: string };
export type ChatAnswer = { answer: string; sources: ChatSource[]; draft?: ChatDraft | null };
export type ChatQuestion = { question: string; conversationId?: string };

type ApiSuccess<T> = { success: true; data: T; message: string | null };
type ApiFailure = { success: false; data: null; code: string; message: string | null };

const fallbackMessages: Record<string, string> = {
  INVALID_INPUT: "질문을 확인해 주세요.",
  UNAUTHORIZED: "로그인이 필요합니다.",
  AI_SERVICE_UNAVAILABLE: "AI 응답이 지연되고 있습니다. 잠시 후 다시 시도해 주세요.",
};

export async function askSpringQuestion(input: ChatQuestion, signal?: AbortSignal): Promise<ChatAnswer> {
  const baseUrl = process.env.NEXT_PUBLIC_AUTH_API_URL;
  if (!baseUrl) throw new Error("AI 서버가 아직 연결되지 않았어요.");
  const token = sessionStorage.getItem("accessToken");
  if (!token) throw new Error(fallbackMessages.UNAUTHORIZED);
  const response = await fetch(`${baseUrl.replace(/\/$/, "")}/api/ai/chat`, {
    method: "POST",
    headers: { "Content-Type": "application/json", Authorization: `Bearer ${token}` },
    body: JSON.stringify(input),
    signal,
  });
  const result = (await response.json().catch(() => null)) as ApiSuccess<ChatAnswer> | ApiFailure | null;
  if (!response.ok || result?.success === false) {
    const code = result && "code" in result ? result.code : "";
    if (response.status === 401) sessionStorage.removeItem("accessToken");
    const message = result?.message;
    throw new Error(typeof message === "string" && message.trim() && message.length <= 200 && !/(?:exception|stack trace|traceback|<html|java\.)/i.test(message) ? message : fallbackMessages[code] ?? (response.status >= 500 ? "서버에 문제가 생겼어요. 잠시 후 다시 시도해 주세요." : "질문을 처리하지 못했어요. 다시 시도해 주세요."));
  }
  if (response.status !== 200 || result?.success !== true || typeof result.data?.answer !== "string") {
    throw new Error("서버 응답을 확인하지 못했어요. 잠시 후 다시 시도해 주세요.");
  }
  return result.data;
}
