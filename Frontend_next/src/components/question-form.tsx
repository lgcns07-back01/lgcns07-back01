"use client";

import { useState, type FormEvent } from "react";

export function QuestionForm() {
  const [question, setQuestion] = useState("");
  const [notice, setNotice] = useState("");
  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setNotice(question.trim() ? "AI 답변 기능을 준비하고 있어요. 입력한 질문은 아직 전송되지 않았어요." : "궁금한 Spring 기능을 입력해 주세요.");
  }
  return <div className="question-area">
    <form className="question-form" onSubmit={handleSubmit}>
      <svg className="question-sparkle" width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinejoin="round" aria-hidden="true"><path d="m9 3 2 5 5 2-5 2-2 5-2-5-5-2 5-2 2-5Zm10 11 1 3 3 1-3 1-1 3-1-3-3-1 3-1 1-3Z" /></svg>
      <label className="sr-only" htmlFor="spring-question">Spring에 대해 질문하기</label>
      <input id="spring-question" name="question" value={question} onChange={(event) => { setQuestion(event.target.value); setNotice(""); }} placeholder="예: @Transactional 사용법이 궁금해요" maxLength={2000} autoComplete="off" aria-describedby="question-notice" />
      <button className="send-button" type="submit" aria-label="질문 보내기"><svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="m21 3-6.5 18-4-7.5L3 9.5 21 3Z" /><path d="m10.5 13.5 5-5" /></svg></button>
    </form>
    <p id="question-notice" className="question-notice" role="status">{notice}</p>
  </div>;
}
