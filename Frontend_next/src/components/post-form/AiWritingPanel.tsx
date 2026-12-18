"use client";
import { useEffect, useRef, useState } from 'react';
import { ArrowUp, Bot, Undo2 } from 'lucide-react';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import { askSpringQuestion, type ChatDraft } from '@/lib/chat';
import styles from './post-form.module.css';
type Snapshot = {title:string;content:string};
export default function AiWritingPanel({postId,read,apply,ready,hidden}:{postId:number|null;read:()=>Snapshot;apply:(draft:Snapshot)=>void;ready:boolean;hidden:boolean}) {
 const [question,setQuestion]=useState('');
 const [turns,setTurns]=useState<{question:string;answer?:string;error?:string}[]>([]);
 const [busy,setBusy]=useState(false);
 const [pending,setPending]=useState<ChatDraft|null>(null);
 const [undo,setUndo]=useState<Snapshot|null>(null);
 const active=useRef<AbortController|null>(null), conversation=useRef<string|null>(null), scroll=useRef<HTMLDivElement>(null);
 const latest=useRef({read,apply,ready}); latest.current={read,apply,ready};
 useEffect(()=>()=>active.current?.abort(),[]);
 useEffect(()=>{if(scroll.current)scroll.current.scrollTop=scroll.current.scrollHeight;},[turns,busy,hidden]);
 function accept(d:Snapshot){const before=latest.current.read();latest.current.apply(d);setUndo(before);setPending(null);}
 async function send(){
  const q=question.trim();if(!q||active.current||!ready||pending)return;
  const before=read();
  // Existing API accepts at most 1000 characters; never silently truncate the document.
  const prompt=before.title||before.content?`현재 작성 중인 글의 제목: ${before.title}\n본문:\n${before.content}\n\n요청: ${q}\n수정 요청이면 전체 수정 초안을 반환해 줘.`:`게시글 초안 작성 요청: ${q}`;
  if(prompt.length>1000){setTurns(t=>[...t,{question:q,error:'현재 본문과 요청이 API의 1000자 제한을 초과합니다. 긴 문서 편집은 백엔드 editorContext 지원이 필요합니다.'}]);return;}
  const controller=new AbortController();active.current=controller;conversation.current??=crypto.randomUUID();setBusy(true);setQuestion('');setTurns(t=>[...t,{question:q}]);
  try{const result=await askSpringQuestion({question:prompt,conversationId:conversation.current},controller.signal);if(controller.signal.aborted)return;
   let message=result.draftWarning ? result.answer+"\n\n"+result.draftWarning : result.answer;
   if(result.draft){const d=result.draft;if(d.postId!==null&&d.postId!==postId)throw new Error('다른 게시글의 초안은 적용할 수 없습니다.');
    const now=latest.current.read();if(latest.current.ready&&now.title===before.title&&now.content===before.content){accept(d);message='AI 수정 결과를 에디터에 반영했습니다.';}else{setPending(d);message='작성 내용이 변경되었습니다. 적용 여부를 선택해 주세요.';}}
   setTurns(t=>t.map((v,i)=>i===t.length-1?{...v,answer:message}:v));
  }catch(e){if(!controller.signal.aborted)setTurns(t=>t.map((v,i)=>i===t.length-1?{...v,error:e instanceof Error?e.message:'요청 실패'}:v));}finally{if(active.current===controller){active.current=null;setBusy(false);}}
 }
 return <aside hidden={hidden} className={styles.aiPanel}><header><Bot size={20}/> <strong>AI 어시스턴트</strong><button type="button" disabled={!undo||busy||!ready} onClick={()=>{if(undo){apply(undo);setUndo(null);}}}><Undo2 size={16}/> 수정 취소</button></header><div ref={scroll} className={styles.aiMessages}>{!turns.length&&<p>작성할 주제나 수정할 내용을 입력해 주세요.</p>}{turns.map((t,i)=><div key={i}><div className={styles.aiBubble}>{t.question}</div><div className={styles.aiReply}><ReactMarkdown remarkPlugins={[remarkGfm]} skipHtml>{t.answer??t.error??'답변 생성 중…'}</ReactMarkdown></div></div>)}{pending&&<div><button type="button" disabled={!ready} onClick={()=>{try{accept(pending);}catch(e){setTurns(t=>[...t,{question:"초안 적용",error:e instanceof Error?e.message:"초안을 적용하지 못했습니다."}]);}}}>AI 수정 적용</button> <button type="button" onClick={()=>setPending(null)}>취소</button></div>}</div><form className={styles.aiComposer} onSubmit={e=>{e.preventDefault();void send();}}><textarea aria-label="AI 요청" placeholder="AI에게 작성 및 수정 요청..." value={question} maxLength={1000} onChange={e=>setQuestion(e.target.value)}/><button type="submit" aria-label="전송" disabled={busy||!ready||!question.trim()||!!pending}><ArrowUp size={20}/></button></form></aside>;
}
