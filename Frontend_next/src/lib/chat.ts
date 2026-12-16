export type ChatSource = { source: string; tech: string; version: string };
export type ChatDraft = { postId: number | null; title: string; content: string };
export type ChatAnswer = { answer: string; sources: ChatSource[]; draft: ChatDraft | null };
export type ChatQuestion = { question: string; conversationId?: string };
export async function apiRequest(path: string, method: string, body: unknown, signal?: AbortSignal) {
  const base = process.env.NEXT_PUBLIC_API_BASE_URL || process.env.NEXT_PUBLIC_AUTH_API_URL;
  const token = sessionStorage.getItem('accessToken');
  if (!base) throw new Error('API 서버 주소를 설정해 주세요.');
  if (!token) throw new Error('로그인이 필요합니다.');
  const response = await fetch(`${base.replace(/\/$/, '')}/api${path}`, {method, headers: {'Content-Type':'application/json', Authorization:`Bearer ${token}`}, body: JSON.stringify(body), signal});
  const result = await response.json().catch(() => null);
  if (!response.ok || result?.success === false) throw new Error(result?.message || `요청 실패 (${response.status})`);
  return result?.data;
}
export async function askSpringQuestion(input: ChatQuestion, signal?: AbortSignal): Promise<ChatAnswer> {
  const data = await apiRequest('/ai/chat','POST',input,signal);
  if (typeof data?.answer !== 'string' || !Array.isArray(data.sources) || !(data.draft === null || (data.draft && (data.draft.postId === null || Number.isInteger(data.draft.postId)) && typeof data.draft.title === 'string' && typeof data.draft.content === 'string'))) throw new Error('AI 응답 형식이 올바르지 않습니다.');
  return data;
}
