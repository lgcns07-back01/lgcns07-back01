"use client";

import { useEffect, useLayoutEffect, useRef, useState } from "react";
import { ArrowUp, Bot, CheckCircle2, Undo2 } from "lucide-react";
import ReactMarkdown from "react-markdown";
import remarkGfm from "remark-gfm";
import { normalizeAiMarkdown } from "@/lib/post-markdown";
import { askSpringQuestion, type ChatAnswer, type ChatDraft } from "@/lib/chat";
import { buildWritingQuestion, getDraftDisposition, sameSnapshot, type Snapshot, type WritingMode } from "./ai-writing";
import styles from "./post-form.module.css";

type Turn = {
  id: string;
  question: string;
  answer?: ChatAnswer;
  error?: string;
  status?: string;
  applied?: boolean;
};
type Pending = { id: string; draft: ChatDraft };
type Undo = { id: string; before: Snapshot };

export default function AiWritingPanel({postId,read,apply,ready,hidden}:{
  postId:number|null; read:()=>Snapshot; apply:(draft:Snapshot)=>void; ready:boolean; hidden:boolean;
}) {
  const [mode,setMode] = useState<WritingMode>("write");
  const [question,setQuestion] = useState("");
  const [turns,setTurns] = useState<Turn[]>([]);
  const [busy,setBusy] = useState(false);
  const [pending,setPending] = useState<Pending|null>(null);
  const [undo,setUndo] = useState<Undo|null>(null);
  const [notice,setNotice] = useState("");
  const active = useRef<AbortController|null>(null);
  const conversation = useRef<string|null>(null);
  const scroll = useRef<HTMLDivElement>(null);
  const latest = useRef({postId,read,apply,ready});
  useLayoutEffect(()=>{latest.current = {postId,read,apply,ready};},[postId,read,apply,ready]);

  useEffect(()=>()=>active.current?.abort(),[]);
  useEffect(()=>{if(scroll.current)scroll.current.scrollTop=scroll.current.scrollHeight;},[turns,busy,hidden,pending]);

  function updateTurn(id:string, patch:Partial<Turn>) {
    setTurns(t=>t.map(v=>v.id===id?{...v,...patch}:v));
  }

  function accept(id:string,draft:ChatDraft) {
    const disposition = getDraftDisposition(draft,"write",latest.current.postId);
    if (disposition === "wrong-target" || disposition === "expired") {
      updateTurn(id,{status:disposition==="expired"?"AI 편집 기록이 만료되었습니다. 다시 요청해 주세요.":"다른 게시글의 초안은 적용할 수 없습니다."});
      setPending(null);
      return;
    }
    try {
      const before = latest.current.read();
      // Only the title and text are applied. The existing draft ID, version, category and edit record remain untouched.
      latest.current.apply({title:draft.title,content:normalizeAiMarkdown(draft.content)});
      setUndo({id,before});
      setPending(null);
      updateTurn(id,{status:"에디터에 반영되었습니다.",applied:true});
    } catch(e) {
      updateTurn(id,{status:e instanceof Error?e.message:"초안을 적용하지 못했습니다."});
      setPending(null);
    }
  }

  function undoLast() {
    if(!undo||!ready||busy||pending)return;
    try {
      apply(undo.before);
      updateTurn(undo.id,{status:"AI 수정이 취소되었습니다.",applied:false});
      setUndo(null);
    } catch(e) {setNotice(e instanceof Error?e.message:"수정을 취소하지 못했습니다.");}
  }

  async function send() {
    const q=question.trim();
    if(!q||active.current||!ready||pending)return;
    const before=read();
    const requestMode=mode;
    const prompt=buildWritingQuestion(q,before,requestMode);
    if(prompt.length>1000) {
      setNotice(requestMode==="write"
        ?"현재 본문과 요청을 합하면 1,000자를 초과합니다. 일반 질문은 ‘질문’ 모드를 사용해 주세요."
        :"질문은 1,000자 이하로 입력해 주세요.");
      return;
    }
    const id=crypto.randomUUID();
    const controller=new AbortController();
    active.current=controller;
    conversation.current??=crypto.randomUUID();
    setBusy(true);setQuestion("");setNotice("");
    setTurns(t=>[...t,{id,question:q}]);
    try {
      const result=await askSpringQuestion({question:prompt,conversationId:conversation.current},controller.signal);
      if(controller.signal.aborted)return;
      // Preserve the server's answer and sources, even if applying the draft fails.
      updateTurn(id,{answer:result});
      const disposition=getDraftDisposition(result.draft,requestMode,latest.current.postId);
      if(disposition==="answer-only") {
        if(!result.draftWarning)updateTurn(id,{status:requestMode==="write"
          ?"AI가 게시글 초안을 반환하지 않았습니다. 작성·수정 요청을 다시 시도해 주세요."
          :"에디터 내용 변경 없음"});
      } else if(disposition==="question-mode") {
        updateTurn(id,{status:"질문 모드에서는 초안을 적용하지 않습니다. 작성·수정 모드에서 요청해 주세요."});
      } else if(disposition==="wrong-target") {
        updateTurn(id,{status:"다른 게시글의 초안은 적용할 수 없습니다."});
      } else if(disposition==="expired") {
        updateTurn(id,{status:"AI 편집 기록이 만료되었습니다. 다시 요청해 주세요."});
      } else if(result.draft) {
        const now=latest.current.read();
        // An explicitly retrieved server post is not the same as the current unsaved editor snapshot.
        // Require confirmation rather than silently replacing the working text.
        if(disposition==="confirm"||!latest.current.ready||!sameSnapshot(now,before)) {
          setPending({id,draft:result.draft});
          updateTurn(id,{status:disposition==="confirm"?"원문 기반 수정안입니다. 현재 편집 내용에 적용할지 선택해 주세요.":"작성 내용이 변경되었습니다. 적용 여부를 선택해 주세요."});
        } else accept(id,result.draft);
      }
    } catch(e) {
      if(!controller.signal.aborted)updateTurn(id,{error:e instanceof Error?e.message:"요청 실패"});
    } finally {
      if(active.current===controller){active.current=null;setBusy(false);}
    }
  }

  return (
    <aside hidden={hidden} className={styles.aiPanel}>
      <header><Bot size={20}/><strong>AI 어시스턴트</strong><button type="button" disabled={!undo||busy||!ready||!!pending} onClick={undoLast}><Undo2 size={16}/> 수정 취소</button></header>
      <div className={styles.aiMessages} ref={scroll}>
        {!turns.length&&<p>궁금한 내용이나 작성·수정할 내용을 입력해 주세요.</p>}
        {turns.map(t=>(
          <div key={t.id} className={styles.aiTurn}>
            <div className={styles.aiBubble}>{t.question}</div>
            <div className={styles.aiReply}>
              {t.answer?<ReactMarkdown remarkPlugins={[remarkGfm]} skipHtml>{t.answer.answer}</ReactMarkdown>:t.error?<p role="alert" className={styles.aiError}>{t.error}</p>:<p role="status">답변 생성 중…</p>}
              {!!t.answer?.sources.length&&<details className={styles.aiSources}>
                <summary>참고 문서 ({t.answer.sources.length})</summary>
                <ul>{t.answer.sources.map((source,i)=><li key={i}>
                  <strong>{source.tech} {source.version}</strong>
                  <span>{source.source}</span>
                </li>)}</ul>
              </details>}
              {t.answer?.draftWarning&&<p className={styles.aiError} role="alert">{t.answer.draftWarning}</p>}
              {t.status&&<p role="status" className={t.applied?styles.aiApplied:styles.aiStatus}>{t.applied&&<CheckCircle2 size={15} aria-hidden="true"/>}{t.status}</p>}
              {pending?.id===t.id&&<div className={styles.aiDraftActions}>
                <button type="button" disabled={!ready} onClick={()=>accept(pending.id,pending.draft)}>AI 수정 적용</button>
                <button type="button" onClick={()=>{updateTurn(pending.id,{status:"초안을 적용하지 않았습니다."});setPending(null);}}>취소</button>
              </div>}
            </div>
          </div>
        ))}
      </div>
      {notice&&<p className={styles.aiComposerNotice} role="alert">{notice}</p>}
      <div className={styles.aiModes} role="group" aria-label="AI 요청 유형">
        <button type="button" aria-pressed={mode==="question"} disabled={busy||!!pending} onClick={()=>{setMode("question");setNotice("");}}>질문</button>
        <button type="button" aria-pressed={mode==="write"} disabled={busy||!!pending} onClick={()=>{setMode("write");setNotice("");}}>작성·수정</button>
      </div>
      <form className={styles.aiComposer} onSubmit={e=>{e.preventDefault();void send();}}>
        <textarea aria-label="AI 요청" placeholder={mode==="question"?"질문을 입력하세요.":"작성·수정 요청 입력"} value={question} maxLength={1000} onChange={e=>{setQuestion(e.target.value);setNotice("");}} onKeyDown={e=>{if(e.key==="Enter"&&!e.shiftKey&&!e.nativeEvent.isComposing&&e.keyCode!==229){e.preventDefault();void send();}}}/>
        <button type="submit" aria-label="전송" disabled={busy||!ready||!question.trim()||!!pending}><ArrowUp size={20}/></button>
      </form>
    </aside>
  );
}
