"use client";

import { useState } from "react";
import { QuestionForm } from "./question-form";
import styles from "./floating-chat.module.css";

export function FloatingChat() {
  const [open, setOpen] = useState(false);
  return <div className={styles.floating}>
    {open && <section className={styles.panel} aria-label="AI 챗봇">
      <div className={styles.heading}><h2>AI 챗봇</h2><button type="button" onClick={() => setOpen(false)} aria-label="챗봇 닫기">×</button></div>
      <div className={styles.content}><p>Spring 공식 문서에 대해 질문해 보세요.</p><QuestionForm inputId="floating-spring-question" /></div>
    </section>}
    <button className={styles.launcher} type="button" onClick={() => setOpen((value) => !value)} aria-label={open ? "챗봇 닫기" : "AI 챗봇 열기"} aria-expanded={open}>
      <svg width="27" height="27" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M20 11.5a8 8 0 0 1-8 8 8.4 8.4 0 0 1-3.5-.8L4 20l1.3-4.5A8 8 0 1 1 20 11.5Z" /><path d="M8 11.5h8M8 14.5h5" /></svg>
    </button>
  </div>;
}
