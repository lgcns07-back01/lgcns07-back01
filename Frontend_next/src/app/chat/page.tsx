"use client";
import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { ArrowUp } from "lucide-react";
import { useRouter } from "next/navigation";
import ReactMarkdown from "react-markdown";
import remarkGfm from "remark-gfm";
import { askSpringQuestion, selectChatDraft, type ChatAnswer, type ChatDraft } from "@/lib/chat";
import { useAuth } from "@/components/auth-context";
import styles from "./chat.module.css";

type Turn = { id: string; question: string; answer?: ChatAnswer; error?: string };

export default function ChatPage() {
  const { user, loadingUser } = useAuth();
  const router = useRouter();
  useEffect(() => {
    if (!loadingUser && !user) router.replace("/");
  }, [loadingUser, user, router]);
  if (!user) return null;
  return <ChatContent key={user.id} userId={user.id} />;
}

function ChatContent({userId}:{userId:number}) {
  const router = useRouter();
  const [turns, setTurns] = useState<Turn[]>([]);
  const [question, setQuestion] = useState("");
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");
  const [copied, setCopied] = useState("");
  const conversation = useRef<string | null>(null);
  const active = useRef<AbortController | null>(null);
  const ownerToken = useRef<string | null>(null);
  const scroll = useRef<HTMLDivElement>(null);
  const input = useRef<HTMLTextAreaElement>(null);
  const send = useCallback(async (raw: string) => {
    const value = raw.trim();
    if (!value || value.length > 1000 || active.current) return;
    const token = sessionStorage.getItem("accessToken");
    if (!token) { setNotice("로그인 후 질문해 주세요."); return; }
    if (ownerToken.current !== token) { conversation.current = null; setTurns([]); ownerToken.current = token; }
    const controller = new AbortController(); active.current = controller;
    const id = crypto.randomUUID(); conversation.current ??= crypto.randomUUID();
    setTurns(prev=>[...prev,{id,question:value}]); setBusy(true); setNotice(""); setQuestion("");
    try {
      const answer = await askSpringQuestion({question:value,conversationId:conversation.current},controller.signal);
      if (!controller.signal.aborted) setTurns(prev=>prev.map(t=>t.id===id?{...t,answer}:t));
    } catch(error) {
      if (!controller.signal.aborted) setTurns(prev=>prev.map(t=>t.id===id?{...t,error:error instanceof Error?error.message:"답변을 받지 못했습니다."}:t));
    } finally { if(active.current===controller){active.current=null;setBusy(false);} }
  }, []);
  useEffect(()=>{
    // Defer consumption until the development Strict Mode setup/cleanup cycle is over.
    const timer=window.setTimeout(()=>{const first=sessionStorage.getItem("chat:firstQuestion");if(first){sessionStorage.removeItem("chat:firstQuestion");void send(first);}},0);
    return ()=>{window.clearTimeout(timer);active.current?.abort();active.current=null;};
  },[send]);
  useEffect(()=>{const el=scroll.current;if(el)el.scrollTop=el.scrollHeight;},[turns,busy]);
  function reset(){active.current?.abort();active.current=null;conversation.current=null;setTurns([]);setBusy(false);setQuestion("");setNotice("");setCopied("");input.current?.focus();}
  function submit(e:FormEvent){e.preventDefault();void send(question);}
  function openDraft(draft:ChatDraft){try{if(sessionStorage.getItem("accessToken")!==ownerToken.current)throw new Error("로그인 상태가 변경되었습니다. 다시 질문해 주세요.");router.push(selectChatDraft(draft,userId));}catch(e){setNotice(e instanceof Error?e.message:"초안을 열지 못했습니다.");}}
  async function copy(id:string,value:string){try{await navigator.clipboard.writeText(value);setCopied(id);}catch{setNotice("복사하지 못했습니다.");}}
  return <main className={styles.chat}>
    <div className={styles.toolbar}><h1>AI 대화</h1><button type="button" onClick={reset}>＋ 새 대화</button></div>
    <div className={styles.scroll} ref={scroll}>
      <div className={styles.thread}>
        {!turns.length&&<div className={styles.empty}><span>✦</span><h2>무엇이 궁금하신가요?</h2><p>Spring 공식 문서를 기반으로 질문해 보세요.</p></div>}
        {turns.map(turn=><section key={turn.id} className={styles.turn}>
          <div className={styles.userRow}><div className={styles.bubble}>{turn.question}</div></div>
          <div className={styles.aiRow}><span className={styles.avatar} aria-hidden="true">✦</span><div className={styles.reply}>
            {turn.answer?<><div className={styles.markdown}><ReactMarkdown remarkPlugins={[remarkGfm]} skipHtml>{turn.answer.answer}</ReactMarkdown></div>
              {!!turn.answer.sources.length&&<details className={styles.sources}><summary>참고 문서 ({turn.answer.sources.length})</summary><ul>{turn.answer.sources.map((s,i)=><li key={i}><strong>{s.tech} {s.version}</strong><br/>{s.source}</li>)}</ul></details>}
              {turn.answer.draftWarning&&<p role="status">{turn.answer.draftWarning}</p>}{turn.answer.draft&&<div className={styles.draft}><small>{turn.answer.draft.postId===null?"새 게시글 작성안":`${turn.answer.draft.postId}번 게시글 수정안`}</small><h3>{turn.answer.draft.title}</h3><div className={styles.preview}>{turn.answer.draft.content}</div><button type="button" onClick={()=>openDraft(turn.answer!.draft!)}>{turn.answer.draft.postId===null?"글 작성 화면에서 열기":"글 수정 화면에서 열기"}</button></div>}
              <button className={styles.copy} type="button" onClick={()=>void copy(turn.id,turn.answer!.answer)}>{copied===turn.id?"복사 완료":"답변 복사"}</button>
            </>:turn.error?<div role="alert" className={styles.error}>{turn.error}<button type="button" onClick={()=>{setQuestion(turn.question);input.current?.focus();}}>질문 다시 입력</button></div>:<div role="status" className={styles.loading}><i/><i/><i/><span>답변을 생성하고 있어요</span></div>}
          </div></div>
        </section>)}
      </div>
    </div>
    <footer className={styles.footer}><form onSubmit={submit} className={styles.composer}>
      <textarea ref={input} rows={2} aria-label="추가 질문" placeholder="추가 질문을 입력하세요." maxLength={1000} value={question} onChange={e=>{setQuestion(e.target.value);setNotice("");}} onKeyDown={e=>{if(e.key==="Enter"&&!e.shiftKey&&!e.nativeEvent.isComposing&&e.keyCode!==229){e.preventDefault();if(!busy)void send(question);}}}/>
      <div className={styles.controls}><small>{question.length}/1000</small><button type="submit" disabled={busy||!question.trim()} aria-label="질문 보내기"><ArrowUp size={20} strokeWidth={1.75} aria-hidden="true" /></button></div>
    </form>{notice&&<p role="status" className={styles.error}>{notice}</p>}<p className={styles.disclaimer}>AI 답변에는 오류가 있을 수 있습니다.</p></footer>
  </main>;
}
