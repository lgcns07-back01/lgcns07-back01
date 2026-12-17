export type DraftInput = { title: string; content: string; categoryId: number | null };
export type Draft = DraftInput & { draftId: number; kind: 'NEW' | 'EDIT'; originalPostId: number | null; basePostUpdatedAt: string | null; version: number; updatedAt: string };
export type DraftPage = { content: Draft[]; totalElements: number; totalPages: number; page: number; size: number; first: boolean; last: boolean };
export type DraftSaved = { draftId: number; version: number; updatedAt: string };
export const DRAFTS_CHANGED = 'drafts:changed';
async function request(path: string, method = 'GET', body?: object, signal?: AbortSignal) {
  const base = process.env.NEXT_PUBLIC_API_BASE_URL || process.env.NEXT_PUBLIC_AUTH_API_URL;
  const token = sessionStorage.getItem('accessToken');
  if (!base || !token) throw new Error('API 주소 또는 로그인 정보를 확인해 주세요.');
  const response = await fetch(`${base.replace(/\/$/, '')}/api/drafts${path}`, { method, signal, cache: 'no-store', headers: { Authorization: `Bearer ${token}`, ...(body ? {'Content-Type':'application/json'} : {}) }, ...(body ? {body: JSON.stringify(body)} : {}) });
  const result = await response.json().catch(() => null);
  if (!response.ok) throw new Error(result?.message || `임시저장 요청 실패 (${response.status})`);
  return result?.data;
}
export async function listDrafts(page = 0, signal?: AbortSignal): Promise<DraftPage> {
  return request(`?page=${page}&size=10`, 'GET', undefined, signal);
}
export async function getDraft(id: number, signal?: AbortSignal): Promise<Draft> {
  return request(`/${id}`, 'GET', undefined, signal);
}
export async function saveDraft(id: number | null, body: DraftInput, version: number | null, requestId: string, originalPostId: number | null, basePostUpdatedAt: string | null): Promise<DraftSaved> {
  const data = await request(id === null ? '' : `/${id}`, id === null ? 'POST' : 'PUT', id === null ? {...body, requestId, originalPostId, basePostUpdatedAt} : {...body, version});
  window.dispatchEvent(new Event(DRAFTS_CHANGED));
  return data;
}
export async function deleteDraft(id: number, version: number) {
  await request(`/${id}?version=${version}`, 'DELETE');
  window.dispatchEvent(new Event(DRAFTS_CHANGED));
}
export async function publishDraft(id: number, version: number): Promise<{postId: number}> {
  const data = await request(`/${id}/publish`, 'POST', {version});
  window.dispatchEvent(new Event(DRAFTS_CHANGED));
  return data;
}
