"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";
import {useAuth} from "@/components/auth-context";
import { useRouter } from "next/navigation";
import { askSpringQuestion, selectChatDraft, type ChatAnswer } from "@/lib/chat";

const maxQuestionLength = 1000;

export function QuestionForm({ inputId = "spring-question" }: { inputId?: string }) {
  const {user}=useAuth();
  return <QuestionContent key={user?.id??0} inputId={inputId} userId={user?.id??0}/>;
}
function QuestionContent({inputId,userId}:{inputId:string;userId:number}) {
  const [question, setQuestion] = useState("");
  const [notice, setNotice] = useState("");
  const [messages, setMessages] = useState<{question: string; answer: ChatAnswer}[]>([]);
  const conversation = useRef<string | null>(null);
  const router = useRouter();
  const [loading, setLoading] = useState(false);
  const requestRef = useRef<AbortController | null>(null);
  const ownerToken = useRef<string|null>(null);

  useEffect(() => () => requestRef.current?.abort(), []);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (requestRef.current) return;
    const token=sessionStorage.getItem("accessToken");
    if (!userId||!token){setNotice("로그인 후 이용해 주세요.");return;}
    if(ownerToken.current!==token){ownerToken.current=token;setMessages([]);conversation.current=null;}
    const value = question.trim();
    if (!value) { setNotice("질문을 입력해 주세요."); return; }
    if (value.length > maxQuestionLength) { setNotice(`질문은 ${maxQuestionLength}자 이하로 입력해 주세요.`); return; }
    const controller = new AbortController();
    requestRef.current = controller;
    setLoading(true);
    setNotice("");
    conversation.current ??= crypto.randomUUID();
    try {
      const result = await askSpringQuestion({ question: value, conversationId: conversation.current }, controller.signal);
      if (!controller.signal.aborted && token===sessionStorage.getItem("accessToken")) { setMessages(previous => [...previous, {question: value, answer: result}]); setQuestion(""); }
    } catch (error) {
      if (!controller.signal.aborted) setNotice(error instanceof TypeError ? "서버에 연결하지 못했어요. 잠시 후 다시 시도해 주세요." : error instanceof Error ? error.message : "질문을 처리하지 못했어요. 다시 시도해 주세요.");
    } finally {
      requestRef.current = null;
      setLoading(false);
    }
  }

  return <div className="question-area">
    <form className="question-form" onSubmit={handleSubmit}>
      <svg className="question-sparkle" width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinejoin="round" aria-hidden="true"><path d="m9 3 2 5 5 2-5 2-2 5-2-5-5-2 5-2 2-5Zm10 11 1 3 3 1-3 1-1 3-1-3-3-1 3-1 1-3Z" /></svg>
      <label className="sr-only" htmlFor={inputId}>Spring에 대해 질문하기</label>
      <input id={inputId} name="question" value={question} onChange={(event) => { setQuestion(event.target.value); setNotice(""); }} placeholder="예: @Transactional 사용법이 궁금해요" maxLength={maxQuestionLength} autoComplete="off" aria-describedby={`${inputId}-notice`} disabled={loading} />
      <button className="send-button" type="submit" aria-label="질문 보내기" disabled={loading}><svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="m21 3-6.5 18-4-7.5L3 9.5 21 3Z" /><path d="m10.5 13.5 5-5" /></svg></button>
    </form>
    <p id={`${inputId}-notice`} className="question-notice" role="status">{loading ? "답변을 생성하고 있어요…" : notice}</p>
    {messages.map(({question: asked, answer}, index) => <section key={index} className="answer-card" aria-label="AI 답변">
      <h2>AI 답변</h2><p className="text-sm text-gray-500">질문: {asked}</p>
      <p className="answer-text">{answer.answer}</p>
      {answer.sources?.length > 0 && <div className="answer-sources"><h3>출처</h3><ul>{answer.sources.map((item, index) => <li key={`${item.source}-${index}`}>{item.source} · {item.tech} {item.version}</li>)}</ul></div>}
      {answer.draftWarning&&<p role="status">{answer.draftWarning}</p>}{answer.draft && <div className="answer-draft"><h3>생성된 초안</h3><strong>{answer.draft.title}</strong><p className="whitespace-pre-wrap">{answer.draft.content}</p><button type="button" className="rounded bg-emerald-700 px-3 py-2 text-white" onClick={() => { try{if(ownerToken.current!==sessionStorage.getItem("accessToken"))throw new Error("로그인 상태가 변경되었습니다.");router.push(selectChatDraft(answer.draft,userId));}catch(e){setNotice(e instanceof Error?e.message:"초안을 열지 못했습니다.");} }}>초안 적용</button></div>}
    </section>)}
  </div>;
}
