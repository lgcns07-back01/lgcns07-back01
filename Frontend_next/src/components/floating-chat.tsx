"use client";
import { FileText, FilePenLine, BookOpen, Plus, X, ChevronRight, ArrowUp, MessageSquare } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { usePathname, useRouter } from "next/navigation";
import ReactMarkdown from "react-markdown";
import remarkGfm from "remark-gfm";
import { askSpringQuestion, type ChatAnswer } from "@/lib/chat";
import { useAuth } from "./auth-context";
import styles from "./floating-chat.module.css";

type Turn = { id: string; question: string; answer?: ChatAnswer; error?: string };
type Ownership = { postId: number; isOwner: boolean; token: string | null };
// Call from the detail page after its real API response confirms ownership.
export function publishPostOwnership(postId: number, isOwner: boolean) {
  window.dispatchEvent(new CustomEvent<Ownership>("ai:post-ownership", {detail:{postId,isOwner,token:sessionStorage.getItem("accessToken")}}));
}
export function FloatingChat() {
  const pathname = usePathname();
  const { user } = useAuth();
  if (!user || pathname === "/chat") return null;
  return <Assistant key={pathname} pathname={pathname}/>;
}
function Assistant({pathname}:{pathname:string}) {
  const router=useRouter();
  const match=pathname.match(/^\/posts\/(\d+)$/);
  const postId=match?Number(match[1]):null;
  const [ownership,setOwnership]=useState<Ownership|null>(null);
  const [open,setOpen]=useState(false);
  const [question,setQuestion]=useState("");
  const [turns,setTurns]=useState<Turn[]>([]);
  const [busy,setBusy]=useState(false);
  const [notice,setNotice]=useState("");
  const active=useRef<AbortController|null>(null);
  const conversation=useRef<string|null>(null);
  const ownerToken=useRef<string|null>(null);
  const input=useRef<HTMLTextAreaElement>(null);
  const scroll=useRef<HTMLDivElement>(null);
  useEffect(()=>{const listener=(e:Event)=>setOwnership((e as CustomEvent<Ownership>).detail);window.addEventListener("ai:post-ownership",listener);return()=>{window.removeEventListener("ai:post-ownership",listener);active.current?.abort();active.current=null;};},[]);
  useEffect(()=>{if(scroll.current)scroll.current.scrollTop=scroll.current.scrollHeight;},[turns,busy,open]);
  function reset(){active.current?.abort();active.current=null;conversation.current=null;setTurns([]);setBusy(false);setNotice("");setQuestion("");}
  function toggle(){const token=sessionStorage.getItem("accessToken");if(ownerToken.current!==token){reset();ownerToken.current=token;}setOpen(v=>!v);}
  async function send(raw:string){const value=raw.trim();if(!value||active.current||value.length>1000)return;const token=sessionStorage.getItem("accessToken");if(!token){setNotice("로그인 후 이용해 주세요.");return;}if(ownerToken.current!==token){reset();ownerToken.current=token;}const controller=new AbortController();active.current=controller;conversation.current??=crypto.randomUUID();const id=crypto.randomUUID();setTurns(prev=>[...prev,{id,question:value}]);setBusy(true);setNotice("");setQuestion("");try{const answer=await askSpringQuestion({question:value,conversationId:conversation.current},controller.signal);if(!controller.signal.aborted)setTurns(prev=>prev.map(t=>t.id===id?{...t,answer}:t));}catch(e){if(!controller.signal.aborted)setTurns(prev=>prev.map(t=>t.id===id?{...t,error:e instanceof Error?e.message:"요청 실패"}:t));}finally{if(active.current===controller){active.current=null;setBusy(false);}}}
  function prepare(value:string){setQuestion(value);input.current?.focus();}
  const canEdit=postId!==null&&ownership?.postId===postId&&ownership.isOwner&&ownership.token===ownerToken.current&&!!ownerToken.current;
  const actions=[...(postId!==null?[{icon:FileText,title:"게시글 요약",desc:"현재 게시글의 핵심 내용 요약",run:()=>void send(`${postId}번 게시글을 요약해 줘.`)}]:[]),...(canEdit?[{icon:FilePenLine,title:"게시글 수정",desc:"현재 게시글의 내용 개선",run:()=>prepare(`${postId}번 게시글을 더 쉽게 수정해 줘.`)}]:[]),{icon:BookOpen,title:"공식 문서 설명",desc:"Spring 공식 문서 기반 질문",run:()=>prepare("Spring 공식 문서를 기반으로 설명해 줘: ")},{icon:Plus,title:"게시글 작성",desc:"AI 기술 블로그 초안 생성",run:()=>prepare("Spring 공식 문서를 기반으로 게시글 초안을 작성해 줘. 주제: ")}];
  return <div className={styles.floating}>{open&&<section className={styles.panel} aria-label="AI 어시스턴트"><header className={styles.heading}><div><h2>AI 어시스턴트</h2><small>무엇을 도와드릴까요?</small></div><button type="button" onClick={()=>setOpen(false)} aria-label="닫기"><X size={22} strokeWidth={1.75} aria-hidden="true" /></button></header><div className={styles.toolbar}><button type="button" onClick={reset}><Plus size={15} strokeWidth={1.75} aria-hidden="true" />새 대화</button></div><div className={styles.content} ref={scroll}>{!turns.length&&actions.map(a=><button key={a.title} className={styles.action} type="button" onClick={a.run} disabled={busy}><span className={styles.symbol}><a.icon size={23} strokeWidth={1.75} aria-hidden="true" /></span><span><strong>{a.title}</strong><small>{a.desc}</small></span><span aria-hidden="true"><ChevronRight size={16} strokeWidth={1.75} aria-hidden="true" /></span></button>)}{turns.map(t=><div key={t.id} className={styles.turn}><div className={styles.bubble}>{t.question}</div>{t.answer?<div className={styles.reply}><ReactMarkdown remarkPlugins={[remarkGfm]} skipHtml>{t.answer.answer}</ReactMarkdown>{!!t.answer.sources.length&&<details><summary>참고 문서 ({t.answer.sources.length})</summary>{t.answer.sources.map((s,i)=><p key={i}>{s.tech} {s.version} · {s.source}</p>)}</details>}{t.answer.draft&&<div className={styles.draft}><small>AI 생성 초안</small><strong>{t.answer.draft.title}</strong><button type="button" onClick={()=>{const d=t.answer!.draft!;sessionStorage.setItem("aiDraft",JSON.stringify(d));setOpen(false);router.push(d.postId===null?"/posts/new":`/posts/${d.postId}/edit`);}}>초안 열기</button></div>}</div>:<p role="status">{t.error||"답변을 생성하고 있어요…"}</p>}</div>)}</div><form className={styles.composer} onSubmit={e=>{e.preventDefault();void send(question);}}><textarea ref={input} rows={2} maxLength={1000} value={question} onChange={e=>setQuestion(e.target.value)} placeholder="직접 질문하기..." aria-label="AI 질문" onKeyDown={e=>{if(e.key==="Enter"&&!e.shiftKey&&!e.nativeEvent.isComposing&&e.keyCode!==229){e.preventDefault();void send(question);}}}/><button type="submit" disabled={busy||!question.trim()} aria-label="전송"><ArrowUp size={20} strokeWidth={1.75} aria-hidden="true" /></button></form>{notice&&<p className={styles.notice} role="alert">{notice}</p>}</section>}<button className={styles.launcher} type="button" onClick={toggle} aria-label={open?"챗봇 닫기":"AI 챗봇 열기"} aria-expanded={open}><MessageSquare size={27} strokeWidth={1.75} aria-hidden="true" /></button></div>;
}
