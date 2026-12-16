"use client";
import { ArrowUp, Shield, KeyRound, FilePenLine } from "lucide-react";
import { useRef, useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import styles from "../app/home.module.css";

const suggestions = [
  { label: "Spring Security란?", question: "Spring Security란 무엇인가요?", icon: "shield" },
  { label: "JWT 인증 방식", question: "JWT 인증 방식을 설명해 주세요.", icon: "key" },
  { label: "게시글 초안 작성", question: "Spring 공식 문서를 참고해서 JWT 관련 게시글 초안을 작성해 주세요.", icon: "file" },
];
export function HomeQuestionForm() {
  const router = useRouter();
  const input = useRef<HTMLTextAreaElement>(null);
  const [question, setQuestion] = useState("");
  const [notice, setNotice] = useState("");
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const value = question.trim();
    if (!value || value.length > 1000) return;
    try {
      if (!sessionStorage.getItem("accessToken")) { setNotice("로그인 후 질문해 주세요."); return; }
      sessionStorage.setItem("chat:firstQuestion", value);
      router.push("/chat");
    } catch { setNotice("대화 화면을 열지 못했습니다."); }
  }
  return <div className={styles.questionArea}>
    <form className={styles.form} onSubmit={submit}>
      <label className="sr-only" htmlFor="spring-question">Spring에 대해 질문하기</label>
      <textarea ref={input} id="spring-question" rows={2} value={question} maxLength={1000} placeholder="Spring에 대해 무엇이든 질문해 보세요." onChange={e=>{setQuestion(e.target.value);setNotice("");}} onKeyDown={e=>{if(e.key==="Enter"&&!e.shiftKey&&!e.nativeEvent.isComposing){e.preventDefault();e.currentTarget.form?.requestSubmit();}}}/>
      <div className={styles.actions}><button className={styles.send} type="submit" aria-label="질문 보내기" disabled={!question.trim()}><ArrowUp size={22} strokeWidth={1.75} aria-hidden="true" /></button></div>
    </form>
    <div className={styles.suggestions}>{suggestions.map(item=><button key={item.label} type="button" onClick={()=>{setQuestion(item.question);setNotice("");input.current?.focus();}}>{item.icon==="shield"?<Shield size={16} strokeWidth={1.75} aria-hidden="true" />:item.icon==="key"?<KeyRound size={16} strokeWidth={1.75} aria-hidden="true" />:<FilePenLine size={16} strokeWidth={1.75} aria-hidden="true" />}{item.label}</button>)}</div>
    {notice && <p className={styles.notice} role="status">{notice}</p>}
  </div>;
}
