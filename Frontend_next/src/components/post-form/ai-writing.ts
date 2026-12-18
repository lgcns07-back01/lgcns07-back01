import type { ChatDraft } from "@/lib/chat";

export type Snapshot = { title:string; content:string };
export type WritingMode = "question" | "write";
export type DraftDisposition = "answer-only" | "question-mode" | "wrong-target" | "expired" | "confirm" | "apply";

export function sameSnapshot(a:Snapshot,b:Snapshot) {
  return a.title===b.title && a.content===b.content;
}

export function buildWritingQuestion(question:string, snapshot:Snapshot, mode:WritingMode) {
  // Questions do not need the editor text, especially when it exceeds the existing API limit.
  if(mode==="question")return question;
  const instruction="질문·조회·요약만 요청하면 설명만 답하고, 현재 편집기 작성·수정 요청일 때만 제목과 전체 Markdown 본문 초안을 반환해 줘. 제공한 본문을 다듬을 때는 별도 원문 조회 없이 새 글 형태(postId:null)로 반환해 줘.";
  return snapshot.title||snapshot.content
    ? `현재 편집 중인 제목: ${snapshot.title}\n본문:\n${snapshot.content}\n\n사용자 요청: ${question}\n${instruction}`
    : `사용자 요청: ${question}\n${instruction}`;
}

export function getDraftDisposition(draft:ChatDraft|null, mode:WritingMode, postId:number|null, now=Date.now()):DraftDisposition {
  if(!draft)return "answer-only";
  if(mode==="question")return "question-mode";
  if(draft.postId===null)return "apply";
  if(draft.postId!==postId)return "wrong-target";
  if(Date.parse(draft.expiresAt)<=now)return "expired";
  return "confirm";
}
