import { consumeChatDraft } from "@/lib/chat";
import { draftUrl, getDraft, startEdit, type Draft, type DraftInput, type DraftKind } from "@/lib/drafts";
import { normalizeAiMarkdown, validatePostMarkdown } from "@/lib/post-markdown";
import { positiveId } from "@/lib/edit-api";

export type EditorSession = {
  mode: "new" | "post" | "ai" | "draft";
  kind: DraftKind;
  originalPostId: number | null;
  requestId: string | null;
  postVersion: number | null;
  basePostUpdatedAt: string | null;
  expiresAt: string | null;
  draft: Draft | null;
  input: DraftInput;
};
export async function loadEditorSession(userId: number, postId: number | null, draftId: number | null, explicitAI: string | null, canonical: boolean): Promise<EditorSession> {
  const base = {requestId: null, postVersion: null, basePostUpdatedAt: null, expiresAt: null, draft: null};
  let session: EditorSession;
  if (draftId !== null) {
    const d = await getDraft(draftId);
    if (!canonical && ((d.kind === "NEW" && postId !== null) ||
        (d.kind === "EDIT" && d.originalPostId !== null && d.originalPostId !== postId))) throw new Error("임시저장 글의 원문이 일치하지 않습니다. 임시저장 목록에서 열어 주세요.");
    session = {...base, mode:"draft", kind:d.kind, originalPostId:d.originalPostId, basePostUpdatedAt:d.basePostUpdatedAt, draft:d, input:{title:d.title,content:d.content,categoryId:d.categoryId}};
  } else if (explicitAI !== null) {
    const d = consumeChatDraft(explicitAI,userId,postId);
    session = {...base, mode:"ai", kind:d.postId === null ? "NEW" : "EDIT", originalPostId:d.postId, requestId:d.requestId, postVersion:d.postVersion, basePostUpdatedAt:d.basePostUpdatedAt, expiresAt:d.expiresAt, input:{title:d.title,content:normalizeAiMarkdown(d.content),categoryId:d.categoryId}};
  } else if (positiveId(postId)) {
    const d = await startEdit(postId);
    session = {...base, mode:"post", kind:"EDIT", originalPostId:d.originalPostId, requestId:d.requestId, postVersion:d.postVersion, basePostUpdatedAt:d.basePostUpdatedAt, expiresAt:d.expiresAt, input:{title:d.title,content:d.content,categoryId:d.categoryId}};
  } else {
    session = {...base, mode:"new", kind:"NEW", originalPostId:null,input:{title:"",content:"",categoryId:null}};
  }
  const error = validatePostMarkdown(session.input.content);
  if (error) throw new Error(error);
  return session;
}
export {draftUrl};
