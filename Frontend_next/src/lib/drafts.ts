import { badResponse, editRequest, positiveId, validBaseTime, validExpiry, validRequestId, validVersion } from "./edit-api";

export type DraftInput = { title: string; content: string; categoryId: number | null };
export type DraftKind = "NEW" | "EDIT";
export type DraftSummary = Omit<DraftInput, "content"> & { draftId: number; kind: DraftKind; originalPostId: number | null; version: number; updatedAt: string };
export type Draft = DraftSummary & { content: string; basePostUpdatedAt: string | null; createdAt: string };
export type DraftPage = { content: DraftSummary[]; totalElements: number; totalPages: number; page: number; size: number; first: boolean; last: boolean };
export type DraftSaved = { draftId: number; kind: DraftKind; version: number; updatedAt: string };
export type DraftCreate = DraftInput & { requestId: string; originalPostId: number | null; basePostUpdatedAt: string | null };
export type EditPreview = DraftInput & { categoryId: number; requestId: string; originalPostId: number; postVersion: number; basePostUpdatedAt: string; expiresAt: string };

export const DRAFTS_CHANGED = "drafts:changed";
const changed = () => window.dispatchEvent(new Event(DRAFTS_CHANGED));
const kindValid = (kind: unknown): kind is DraftKind => kind === "NEW" || kind === "EDIT";
function inputValid(d: DraftInput) {
  return typeof d.title === "string" && typeof d.content === "string" && (d.categoryId === null || positiveId(d.categoryId));
}
export function sameDraftInput(a: DraftInput, b: DraftInput) {
  return a.title === b.title && a.content === b.content && a.categoryId === b.categoryId;
}
export function draftUrl(id: number) { return `/drafts/${id}/edit`; }

export async function startEdit(postId: number): Promise<EditPreview> {
  const d = await editRequest<EditPreview>("/drafts/edit-previews", "POST", {postId});
  if (!d || !inputValid(d) || d.originalPostId !== postId || !positiveId(d.categoryId) || !validVersion(d.postVersion) || !validRequestId(d.requestId) || !validBaseTime(d.basePostUpdatedAt) || !validExpiry(d.expiresAt)) throw badResponse();
  return d;
}
export async function renewEdit(requestId: string, signal?: AbortSignal) {
  const d = await editRequest<{requestId: string; expiresAt: string}>(`/drafts/edit-previews/${requestId}/renew`, "POST", undefined, signal);
  if (d?.requestId !== requestId || !validExpiry(d.expiresAt)) throw badResponse();
  return d;
}
export async function listDrafts(page = 0, signal?: AbortSignal): Promise<DraftPage> {
  const d = await editRequest<DraftPage>(`/drafts?page=${page}&size=10`, "GET", undefined, signal);
  if (!Array.isArray(d?.content) || !validVersion(d.totalElements) || !validVersion(d.totalPages) || !d.content.every(v => positiveId(v.draftId) && validVersion(v.version) && kindValid(v.kind) && (v.originalPostId === null || positiveId(v.originalPostId)))) throw badResponse();
  return d;
}
export async function getDraft(id: number, signal?: AbortSignal): Promise<Draft> {
  const d = await editRequest<Draft>(`/drafts/${id}`, "GET", undefined, signal);
  if (!d || d.draftId !== id || !inputValid(d) || !kindValid(d.kind) || !validVersion(d.version) ||
      (d.kind === "NEW" ? d.originalPostId !== null || d.basePostUpdatedAt !== null : (d.originalPostId !== null && (!positiveId(d.originalPostId) || !validBaseTime(d.basePostUpdatedAt))))) throw badResponse();
  return d;
}
function checkSaved(d: DraftSaved, kind: DraftKind, id?: number) {
  if (!d || !positiveId(d.draftId) || (id !== undefined && d.draftId !== id) || d.kind !== kind || !validVersion(d.version) || typeof d.updatedAt !== "string") throw badResponse();
  return d;
}
export async function createDraft(body: DraftCreate, kind: DraftKind): Promise<DraftSaved> {
  const d = checkSaved(await editRequest<DraftSaved>("/drafts", "POST", body), kind);
  if (d.version !== 0) throw badResponse();
  changed(); return d;
}
export async function updateDraft(id: number, body: DraftInput, version: number, kind: DraftKind): Promise<DraftSaved> {
  const d = checkSaved(await editRequest<DraftSaved>(`/drafts/${id}`, "PUT", {...body, version}), kind, id);
  changed(); return d;
}
export async function deleteDraft(id: number, version: number) {
  await editRequest(`/drafts/${id}?version=${version}`, "DELETE"); changed();
}
export async function publishDraft(id: number, version: number): Promise<{postId: number}> {
  const d = await editRequest<{postId: number}>(`/drafts/${id}/publish`, "POST", {version});
  if (!positiveId(d?.postId)) throw badResponse();
  changed(); return d;
}
