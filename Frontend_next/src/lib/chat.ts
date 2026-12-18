import { editRequest, positiveId, validBaseTime, validExpiry, validRequestId, validVersion } from "./edit-api";
export type ChatSource = { source: string; tech: string; version: string };
export type ChatDraft = { title: string; content: string; requestId: string } & (
  | { postId: null; basePostUpdatedAt: null; postVersion: null; categoryId: null; expiresAt: null }
  | { postId: number; basePostUpdatedAt: string; postVersion: number; categoryId: number; expiresAt: string }
);
export type ChatAnswer = { answer: string; sources: ChatSource[]; draft: ChatDraft | null; draftWarning?: string };
// editor: 글쓰기 화면의 제목과 본문. 질문과 따로 보내 질문 길이 제한(1,000자)에 포함되지 않습니다.
export type ChatQuestion = { question: string; conversationId?: string; editor?: { title: string; content: string } };
const INVALID_DRAFT_TEXT = "AI 초안의 제목 또는 본문이 올바르지 않습니다. 다시 생성해 주세요.";
const EXPIRED_AI_DRAFT = "AI 편집 기록이 만료되었습니다. 다시 생성해 주세요.";
export const INVALID_AI_DRAFT = "이 AI 초안은 최신 편집 정보가 없습니다. 다시 생성해 주세요.";
function validDraftText(value: unknown): boolean {
  if (!value || typeof value !== "object") return false;
  const d = value as Partial<ChatDraft>;
  return typeof d.title === "string" && !!d.title.trim() && d.title.length <= 255 &&
    typeof d.content === "string" && !!d.content.trim();
}
export function isChatDraft(value: unknown): value is ChatDraft {
  if (!value || typeof value !== "object") return false;
  const d = value as ChatDraft;
  if (!validDraftText(d) || !validRequestId(d.requestId)) return false;
  return d.postId === null
    ? d.basePostUpdatedAt === null && d.postVersion === null && d.categoryId === null && d.expiresAt === null
    : positiveId(d.postId) && validVersion(d.postVersion) && validBaseTime(d.basePostUpdatedAt) && positiveId(d.categoryId) && validExpiry(d.expiresAt);
}
export async function apiRequest(path: string, method: string, body: unknown, signal?: AbortSignal) {
  return editRequest(path, method, body, signal);
}
export async function askSpringQuestion(input: ChatQuestion, signal?: AbortSignal): Promise<ChatAnswer> {
  if (!input.question.trim() || input.question.length > 1000 || (input.conversationId?.length ?? 0) > 64) throw new Error("질문은 1,000자 이하로 입력해 주세요.");
  const data = await editRequest<ChatAnswer>("/ai/chat", "POST", input, signal);
  if (typeof data?.answer !== "string" || !Array.isArray(data.sources)) throw new Error("AI 응답 형식이 올바르지 않습니다.");
  // Legacy results can still display their answer, but cannot start an edit.
  if (data.draft !== null && !isChatDraft(data.draft)) return {...data, draft: null, draftWarning: data.draft && !validDraftText(data.draft) ? INVALID_DRAFT_TEXT : INVALID_AI_DRAFT};
  return data;
}

const TRANSFER_PREFIX = "ai:selected-draft:";
export function clearDraftTransfers() {
  sessionStorage.removeItem("aiDraft");
  for (let i = sessionStorage.length - 1; i >= 0; i--) {
    const key = sessionStorage.key(i);
    if (key?.startsWith(TRANSFER_PREFIX)) sessionStorage.removeItem(key);
  }
}
export function selectChatDraft(draft: unknown, userId: number): string {
  if (!positiveId(userId) || !sessionStorage.getItem("accessToken")) throw new Error("로그인이 필요합니다.");
  if (!isChatDraft(draft)) throw new Error(INVALID_AI_DRAFT);
  if (draft.expiresAt !== null && Date.parse(draft.expiresAt) <= Date.now()) throw new Error(EXPIRED_AI_DRAFT);
  sessionStorage.setItem(TRANSFER_PREFIX + draft.requestId, JSON.stringify({userId, draft}));
  return `${draft.postId === null ? "/posts/new" : `/posts/${draft.postId}/edit`}?aiRequestId=${encodeURIComponent(draft.requestId)}`;
}
export function consumeChatDraft(requestId: string, userId: number, postId: number | null): ChatDraft {
  if (!validRequestId(requestId)) throw new Error(INVALID_AI_DRAFT);
  const key = TRANSFER_PREFIX + requestId;
  const raw = sessionStorage.getItem(key);
  sessionStorage.removeItem(key);
  const stored = raw ? JSON.parse(raw) : null;
  if (stored?.userId !== userId || !isChatDraft(stored.draft) || stored.draft.requestId !== requestId || stored.draft.postId !== postId) throw new Error(INVALID_AI_DRAFT);
  if (stored.draft.expiresAt !== null && Date.parse(stored.draft.expiresAt) <= Date.now()) throw new Error(EXPIRED_AI_DRAFT);
  return stored.draft;
}
