"use client";
import { FileText, FilePenLine, BookOpen, Plus, X, ChevronRight, ArrowUp, Maximize2, Minimize2 } from "lucide-react";
import { useEffect, useRef, useState, type PointerEvent, type ReactNode } from "react";
import { usePathname, useRouter } from "next/navigation";
import ReactMarkdown from "react-markdown";
import remarkGfm from "remark-gfm";
import { askSpringQuestion, selectChatDraft, type ChatAnswer } from "@/lib/chat";
import { useAuth } from "./auth-context";
import styles from "./floating-chat.module.css";

type Point = { x: number; y: number };
const POSITION_KEY = "spring-ai-chat-position";
const SIZE = 58, GAP = 12, EDGE = 12;
function clampPoint(p: Point): Point {
  return {x: Math.max(0, Math.min(p.x, window.innerWidth - SIZE)), y: Math.max(0, Math.min(p.y, window.innerHeight - SIZE))};
}
// Check actual content boxes, not full-width layout wrappers or empty grid gaps.
const CONTENT_SELECTOR = [
  "main article", "main a[href]", "main button", "main input", "main textarea",
  "main select", "main form", "main h1", "main h2", "main h3", "main h4",
  "main p", "main img", "main pre", "main table", "main blockquote", "main li",
  "main [role='alert']", "main [role='status']", "[role='dialog']",
  "header a[href]", "header button", "header input", "header [role='menu']"
].join(",");
function overlapsPageContent(panel: HTMLElement, floating: HTMLElement): boolean {
  const a = panel.getBoundingClientRect();
  for (const element of document.querySelectorAll<HTMLElement>(CONTENT_SELECTOR)) {
    if (floating.contains(element) || element.closest("[hidden], [inert]")) continue;
    const style = window.getComputedStyle(element);
    if (style.visibility !== "visible" || style.display === "none" || !element.getClientRects().length) continue;
    const b = element.getBoundingClientRect();
    if (b.width > 0 && b.height > 0 && a.left < b.right && a.right > b.left && a.top < b.bottom && a.bottom > b.top) return true;
  }
  return false;
}
type Turn = { id: string; question: string; answer?: ChatAnswer; error?: string };
type Ownership = { postId: number; isOwner: boolean; token: string | null };
// Call from the detail page after its real API response confirms ownership.
export function publishPostOwnership(postId: number, isOwner: boolean) {
  window.dispatchEvent(new CustomEvent<Ownership>("ai:post-ownership", {detail:{postId,isOwner,token:sessionStorage.getItem("accessToken")}}));
}
type PostSummaryRequest = { postId: number; accepted: boolean };
export function requestPostSummary(postId: number): boolean {
  const detail: PostSummaryRequest = {postId,accepted:false};
  window.dispatchEvent(new CustomEvent<PostSummaryRequest>("ai:post-summary",{detail}));
  return detail.accepted;
}
export function FloatingChat({children}:{children:ReactNode}) {
  const pathname = usePathname();
  const aiWriting = /^\/posts\/(new|\d+\/edit)$/.test(pathname) || /^\/drafts\/\d+\/edit$/.test(pathname);
  const { user } = useAuth();
  return <>{children}{user && <Assistant key={user.id} userId={user.id} pathname={pathname} hidden={pathname === "/chat" || aiWriting}/>}</>;
}
function Assistant({pathname,userId,hidden}:{pathname:string;userId:number;hidden:boolean}) {
  const router=useRouter();
  const match=pathname.match(/^\/posts\/(\d+)$/);
  const postId=match?Number(match[1]):null;
  const [ownership,setOwnership]=useState<Ownership|null>(null);
  const [open,setOpen]=useState(false);
  const openRef=useRef(false);
  const floatingRef=useRef<HTMLDivElement>(null);
  const panelRef=useRef<HTMLElement>(null);
  const [unread,setUnread]=useState(false);
  function changeOpen(value:boolean){openRef.current=value;setOpen(value);if(value)setUnread(false);}
  const [expanded,setExpanded]=useState(false);
  const large=open&&expanded;
  useEffect(()=>{openRef.current=false;setOpen(false);setExpanded(false);},[pathname]);
  const [position,setPosition]=useState<Point|null>(null);
  const [viewport,setViewport]=useState({w:0,h:0});
  const [dragging,setDragging]=useState(false);
  const drag=useRef<{id:number;start:Point;origin:Point;last:Point;moved:boolean}|null>(null);
  const suppressClick=useRef(false);
  useEffect(()=>{
    function resize(){setViewport({w:window.innerWidth,h:window.innerHeight});setPosition(p=>p?clampPoint(p):null);}
    resize();
    try {const raw=localStorage.getItem(POSITION_KEY);if(raw){const p=JSON.parse(raw);if(Number.isFinite(p.x)&&Number.isFinite(p.y))setPosition(clampPoint(p));}} catch {}
    window.addEventListener("resize",resize);return()=>window.removeEventListener("resize",resize);
  },[]);
  function pointerDown(e:PointerEvent<HTMLButtonElement>){
    if(!e.isPrimary||e.button!==0)return;
    const r=e.currentTarget.getBoundingClientRect();const origin={x:r.left,y:r.top};
    suppressClick.current=false;drag.current={id:e.pointerId,start:{x:e.clientX,y:e.clientY},origin,last:origin,moved:false};
    e.currentTarget.setPointerCapture(e.pointerId);
  }
  function pointerMove(e:PointerEvent<HTMLButtonElement>){
    const d=drag.current;if(!d||d.id!==e.pointerId)return;
    const dx=e.clientX-d.start.x,dy=e.clientY-d.start.y;
    if(!d.moved&&Math.hypot(dx,dy)<5)return;
    d.moved=true;setDragging(true);d.last=clampPoint({x:d.origin.x+dx,y:d.origin.y+dy});setPosition(d.last);
  }
  function pointerEnd(e:PointerEvent<HTMLButtonElement>){
    const d=drag.current;if(!d||d.id!==e.pointerId)return;
    drag.current=null;setDragging(false);suppressClick.current=d.moved||e.type!=="pointerup";
    if(d.moved){try{localStorage.setItem(POSITION_KEY,JSON.stringify(d.last));}catch{}}
    if(e.currentTarget.hasPointerCapture(e.pointerId))e.currentTarget.releasePointerCapture(e.pointerId);
  }
  const anchor=position??(viewport.w?{x:Math.max(0,viewport.w-SIZE-24),y:Math.max(0,viewport.h-SIZE-24)}:null);
  const panelWidth=Math.min(390,Math.max(1,viewport.w-EDGE*2));
  const panelHeight=Math.min(590,Math.max(1,viewport.h-EDGE*2));
  // Prefer the side toward the viewport center; clamp both axes to keep the panel visible.
  const panelPosition=anchor&&viewport.w?{
    left:Math.max(EDGE,Math.min(anchor.x+SIZE/2>viewport.w/2?anchor.x+SIZE-panelWidth:anchor.x,viewport.w-panelWidth-EDGE)),
    top:Math.max(EDGE,Math.min(anchor.y+SIZE/2>viewport.h/2?anchor.y-GAP-panelHeight:anchor.y+SIZE+GAP,viewport.h-panelHeight-EDGE)),
    width:panelWidth,height:panelHeight
  }:undefined;
  const [question,setQuestion]=useState("");
  const [turns,setTurns]=useState<Turn[]>([]);
  const [busy,setBusy]=useState(false);
  const [notice,setNotice]=useState("");
  const active=useRef<AbortController|null>(null);
  const conversation=useRef<string|null>(null);
  const ownerToken=useRef<string|null>(null);
  const storageKey=`spring-ai-chat:${userId}`;
  const [restored,setRestored]=useState(false);
  useEffect(()=>{
    ownerToken.current=sessionStorage.getItem("accessToken");
    try {
      const raw=sessionStorage.getItem(storageKey);
      if(raw){const saved=JSON.parse(raw);if(Array.isArray(saved.turns))setTurns(saved.turns.map((t:Turn)=>t.answer||t.error?t:{...t,error:"답변 생성이 중단되었습니다. 다시 질문해 주세요."}));if(typeof saved.conversationId==="string")conversation.current=saved.conversationId;}
    } catch {}
    setRestored(true);
  },[storageKey]);
  useEffect(()=>{
    if(!restored||!ownerToken.current||sessionStorage.getItem("accessToken")!==ownerToken.current)return;
    try {if(turns.length)sessionStorage.setItem(storageKey,JSON.stringify({turns,conversationId:conversation.current}));else sessionStorage.removeItem(storageKey);} catch {}
  },[turns,restored,storageKey]);
  const input=useRef<HTMLTextAreaElement>(null);
  const scroll=useRef<HTMLDivElement>(null);
  useEffect(()=>{const listener=(e:Event)=>setOwnership((e as CustomEvent<Ownership>).detail);window.addEventListener("ai:post-ownership",listener);return()=>{window.removeEventListener("ai:post-ownership",listener);active.current?.abort();active.current=null;};},[]);
  useEffect(()=>{if(scroll.current)scroll.current.scrollTop=scroll.current.scrollHeight;},[turns,busy,open,expanded]);
  function close(){changeOpen(false);setExpanded(false);}
  useEffect(()=>{
    if(!open)return;
    function dismiss(){openRef.current=false;setOpen(false);setExpanded(false);}
    function onKey(e:KeyboardEvent){if(e.key==="Escape")dismiss();}
    function onOutside(e:globalThis.PointerEvent){
      const floating = floatingRef.current;
      const panel = panelRef.current;
      if (!(e.target instanceof Node) || !floating || floating.contains(e.target)) return;
      if (!panel || overlapsPageContent(panel, floating)) dismiss();
    }
    window.addEventListener("keydown",onKey);
    if(!large)document.addEventListener("pointerdown",onOutside,true);
    return()=>{window.removeEventListener("keydown",onKey);document.removeEventListener("pointerdown",onOutside,true);};
  },[open,large]);
  function reset(){try{sessionStorage.removeItem(storageKey);}catch{}setUnread(false);active.current?.abort();active.current=null;conversation.current=null;setTurns([]);setBusy(false);setNotice("");setQuestion("");}
  function toggle(){const token=sessionStorage.getItem("accessToken");if(ownerToken.current!==token){reset();ownerToken.current=token;}setExpanded(false);changeOpen(!openRef.current);}
  async function send(raw:string,preserveComposer=false){const value=raw.trim();if(!restored||!value||active.current||value.length>1000)return;const token=sessionStorage.getItem("accessToken");if(!token){setNotice("로그인 후 이용해 주세요.");return;}if(ownerToken.current!==token){reset();ownerToken.current=token;}const controller=new AbortController();active.current=controller;conversation.current??=crypto.randomUUID();const id=crypto.randomUUID();setTurns(prev=>[...prev,{id,question:value}]);setBusy(true);setNotice("");if(!preserveComposer)setQuestion("");try{const answer=await askSpringQuestion({question:value,conversationId:conversation.current},controller.signal);if(!controller.signal.aborted){setTurns(prev=>prev.map(t=>t.id===id?{...t,answer}:t));if(!openRef.current)setUnread(true);}}catch(e){if(!controller.signal.aborted){setTurns(prev=>prev.map(t=>t.id===id?{...t,error:e instanceof Error?e.message:"요청 실패"}:t));if(!openRef.current)setUnread(true);}}finally{if(active.current===controller){active.current=null;setBusy(false);}}}
  useEffect(()=>{
    function onHomeQuestion(event:Event){
      const detail=(event as CustomEvent<{question:string;accepted:boolean;expandOnly?:boolean}>).detail;
      if(!restored||pathname!=="/"||!detail||typeof detail.question!=="string")return;
      const value=detail.question.trim();
      const token=sessionStorage.getItem("accessToken");
      if(detail.expandOnly){
        if(!token||hidden||detail.question.length>1000)return;
        const sameOwner=ownerToken.current===token;
        if(!sameOwner){reset();ownerToken.current=token;}
        if(sameOwner&&value&&question.trim()&&question!==detail.question){changeOpen(true);setExpanded(true);return;}
        if(value)setQuestion(detail.question);
        detail.accepted=true;
        changeOpen(true);setExpanded(true);
        return;
      }
      if(!value||value.length>1000||active.current||!token)return;
      detail.accepted=true;
      changeOpen(true);setExpanded(true);void send(value);
    }
    function onPostSummary(event:Event){
      const detail=(event as CustomEvent<PostSummaryRequest>).detail;
      if(!restored||hidden||postId===null||detail?.postId!==postId)return;
      const token=sessionStorage.getItem("accessToken");
      if(!token)return;
      detail.accepted=true;
      // Reuse the existing panel and conversation. Keep any manually typed question.
      changeOpen(true);
      setExpanded(true);
      if(active.current){
        setNotice("현재 답변을 생성 중입니다. 완료 후 AI 요약을 다시 눌러 주세요.");
        return;
      }
      void send(`${postId}번 게시글을 요약해 줘.`,true);
    }
    window.addEventListener("ai:home-question",onHomeQuestion);
    window.addEventListener("ai:post-summary",onPostSummary);
    return()=>{
      window.removeEventListener("ai:home-question",onHomeQuestion);
      window.removeEventListener("ai:post-summary",onPostSummary);
    };
  });
  function prepare(value:string){setQuestion(value);input.current?.focus();}
  const canEdit=postId!==null&&ownership?.postId===postId&&ownership.isOwner&&ownership.token===ownerToken.current&&!!ownerToken.current;
  const actions=[...(postId!==null?[{icon:FileText,title:"게시글 요약",desc:"현재 게시글의 핵심 내용 요약",run:()=>void send(`${postId}번 게시글을 요약해 줘.`,true)}]:[]),...(canEdit?[{icon:FilePenLine,title:"게시글 수정",desc:"현재 게시글의 내용 개선",run:()=>prepare(`${postId}번 게시글을 더 쉽게 수정해 줘.`)}]:[]),{icon:BookOpen,title:"공식 문서 설명",desc:"Spring 공식 문서 기반 질문",run:()=>prepare("Spring 공식 문서를 기반으로 설명해 줘: ")},{icon:Plus,title:"게시글 작성",desc:"AI 기술 블로그 초안 생성",run:()=>{changeOpen(false);router.push("/posts/new");}}];
  if(hidden)return null;
  return <><div ref={floatingRef} className={large?styles.expanded:styles.floating} onClick={large?e=>{if(e.target===e.currentTarget)close();}:undefined}>{open&&<section ref={panelRef} className={styles.panel} style={large?undefined:panelPosition} role={large?"dialog":undefined} aria-modal={large?true:undefined} aria-label="AI 어시스턴트"><header className={styles.heading}><div><h2>AI 어시스턴트</h2><small>무엇을 도와드릴까요?</small></div><div className={styles.headingActions}><button type="button" onClick={()=>setExpanded(v=>!v)} aria-label={large?"챗봇 축소":"챗봇 확대"} title={large?"축소":"확대"}>{large?<Minimize2 size={20}/>:<Maximize2 size={20}/>}</button><button type="button" onClick={close} aria-label="닫기"><X size={22} strokeWidth={1.75} aria-hidden="true" /></button></div></header><div className={styles.toolbar}><button type="button" onClick={reset}><Plus size={15} strokeWidth={1.75} aria-hidden="true" />새 대화</button></div><div className={styles.content} ref={scroll}>{actions.filter(a=>!turns.length||a.title==="게시글 요약"||a.title==="게시글 수정").map(a=><button key={a.title} className={styles.action} type="button" onClick={a.run} disabled={busy}><span className={styles.symbol}><a.icon size={23} strokeWidth={1.75} aria-hidden="true" /></span><span><strong>{a.title}</strong><small>{a.desc}</small></span><span aria-hidden="true"><ChevronRight size={16} strokeWidth={1.75} aria-hidden="true" /></span></button>)}{turns.map(t=><div key={t.id} className={styles.turn}><div className={styles.bubble}>{t.question}</div>{t.answer?<div className={styles.reply}><ReactMarkdown remarkPlugins={[remarkGfm]} skipHtml>{t.answer.answer}</ReactMarkdown>{!!t.answer.sources.length&&<details><summary>참고 문서 ({t.answer.sources.length})</summary>{t.answer.sources.map((s,i)=><p key={i}>{s.tech} {s.version} · {s.source}</p>)}</details>}{t.answer.draftWarning&&<p role="status">{t.answer.draftWarning}</p>}{t.answer.draft&&<div className={styles.draft}><small>{t.answer.draft.postId===null?"새 게시글 작성안":`${t.answer.draft.postId}번 게시글 수정안`}</small><strong>{t.answer.draft.title}</strong><button type="button" onClick={()=>{try{if(sessionStorage.getItem("accessToken")!==ownerToken.current)throw new Error("로그인 상태가 변경되었습니다. 다시 질문해 주세요.");const href=selectChatDraft(t.answer!.draft,userId);changeOpen(false);router.push(href);}catch(e){setNotice(e instanceof Error?e.message:"초안을 열지 못했습니다.");}}}>{t.answer.draft.postId===null?"초안 열기":"수정 초안 열기"}</button></div>}</div>:<p role="status">{t.error||"답변을 생성하고 있어요…"}</p>}</div>)}</div><form className={styles.composer} onSubmit={e=>{e.preventDefault();void send(question);}}><textarea ref={input} rows={2} maxLength={1000} value={question} onChange={e=>setQuestion(e.target.value)} placeholder="직접 질문하기..." aria-label="AI 질문" onKeyDown={e=>{if(e.key==="Enter"&&!e.shiftKey&&!e.nativeEvent.isComposing&&e.keyCode!==229){e.preventDefault();void send(question);}}}/><button type="submit" disabled={busy||!question.trim()} aria-label="전송"><ArrowUp size={20} strokeWidth={1.75} aria-hidden="true" /></button></form>{notice&&<p className={styles.notice} role="alert">{notice}</p>}</section>}{!large&&<button className={`${styles.launcher} ${!open&&unread?styles.unread:""} ${busy?styles.launcherBusy:""}`} style={anchor?{left:anchor.x,top:anchor.y,right:"auto",bottom:"auto",cursor:dragging?"grabbing":"grab"}:undefined} type="button" onPointerDown={pointerDown} onPointerMove={pointerMove} onPointerUp={pointerEnd} onPointerCancel={pointerEnd} onLostPointerCapture={pointerEnd} onClick={e=>{if(e.detail!==0&&suppressClick.current){suppressClick.current=false;return;}toggle();}} aria-label={open?"챗봇 닫기":unread?"AI 챗봇 열기, 새 답변 도착":busy?"AI 챗봇 열기, 답변 대기 중":"AI 챗봇 열기"} aria-expanded={open}><LauncherFace state={busy?"busy":!open&&unread?"unread":"idle"}/>{!open&&unread&&<span className={styles.unreadBadge} aria-hidden="true">!</span>}</button>}</div></>;
}

function LauncherFace({state}:{state:"idle"|"busy"|"unread"}) {
  return <svg className={styles.launcherFace} viewBox="0 0 58 58" aria-hidden="true" focusable="false">
    {state==="busy"&&<circle cx="29" cy="29" r="25" fill="none" stroke="#a7e1c1" strokeWidth="2" strokeDasharray="36 18"><animateTransform attributeName="transform" type="rotate" from="0 29 29" to="360 29 29" dur="2s" repeatCount="indefinite"/></circle>}
    <g key={state}>
      {state!=="busy"&&<animateTransform attributeName="transform" type="translate" values={state==="idle"?"0 0;0 -2;0 0":"0 0;0 -5;0 0"} dur={state==="idle"?"2s":"0.8s"} repeatCount={state==="idle"?"indefinite":"3"}/>}
      <path d="M17 14 H41 Q46 14 46 20 V34 Q46 40 40 40 H25 L17 47 V40 Q12 39 12 34 V20 Q12 14 17 14Z" fill="white"/>
      <rect x="17" y="20" width="24" height="15" rx="7.5" fill="#d8f4e5"/>
      {state==="busy"?<g>{[22,29,36].map((x,i)=><circle key={x} cx={x} cy="27.5" r="2.4" fill="#187b52"><animate attributeName="cy" values="27.5;25.5;27.5;27.5" dur="1.2s" begin={`${i*0.15}s`} repeatCount="indefinite"/></circle>)}</g>:state==="unread"?<g fill="none" stroke="#187b52" strokeWidth="2" strokeLinecap="round"><path d="M20 27 Q23 21 26 27 M32 27 Q35 21 38 27"/><path d="M25 30 Q29 35 33 30"/></g>:<><g fill="#187b52">{[24,34].map(x=><ellipse key={x} cx={x} cy="26" rx="2.3" ry="2.3"><animate attributeName="ry" values="2.3;2.3;0.2;0.2;2.3;2.3" keyTimes="0;0.36;0.42;0.46;0.52;1" dur="3s" repeatCount="indefinite"/></ellipse>)}</g><path d="M26 31 Q29 33 32 31" fill="none" stroke="#187b52" strokeWidth="1.5" strokeLinecap="round"/></>}
    </g>
  </svg>;
}
