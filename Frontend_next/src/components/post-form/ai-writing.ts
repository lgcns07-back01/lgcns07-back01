import type { ChatDraft } from "@/lib/chat";

export type Snapshot = { title:string; content:string };
export type WritingMode = "question" | "write";
export type DraftDisposition = "answer-only" | "question-mode" | "wrong-target" | "expired" | "confirm" | "apply";

export function sameSnapshot(a:Snapshot,b:Snapshot) {
  return a.title===b.title && a.content===b.content;
}

// 서버의 EditorSnapshot 제한과 같은 값입니다.
export const MAX_QUESTION = 1000;
export const MAX_EDITOR_TITLE = 255;
export const MAX_EDITOR_CONTENT = 4000;

export function validateWriting(question:string, snapshot:Snapshot, mode:WritingMode):string|null {
  if(question.length>MAX_QUESTION)return "질문은 1,000자 이하로 입력해 주세요.";
  if(mode==="question")return null;
  if(snapshot.title.length>MAX_EDITOR_TITLE)return "제목은 255자 이하로 줄여 주세요.";
  if(snapshot.content.length>MAX_EDITOR_CONTENT)
    return `AI 도우미는 본문 4,000자까지 고칠 수 있습니다. (현재 ${snapshot.content.length.toLocaleString("ko-KR")}자)`;
  return null;
}

export function getDraftDisposition(draft:ChatDraft|null, mode:WritingMode, postId:number|null, now=Date.now()):DraftDisposition {
  if(!draft)return "answer-only";
  if(mode==="question")return "question-mode";
  if(draft.postId===null)return "apply";
  if(draft.postId!==postId)return "wrong-target";
  if(Date.parse(draft.expiresAt)<=now)return "expired";
  return "confirm";
}
