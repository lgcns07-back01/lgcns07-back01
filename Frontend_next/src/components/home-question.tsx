"use client";
import { useState } from "react";
import Image from "next/image";
import { ArrowUp, Maximize2 } from "lucide-react";
import { useAuth } from "./auth-context";
import styles from "@/app/home.module.css";

export function HomeQuestion(){
  const {user}=useAuth();
  const [question,setQuestion]=useState("");
  const [notice,setNotice]=useState("");
  const [isFocused,setIsFocused]=useState(false);
  function expand(){
    if(!user){setNotice("로그인 후 질문하실 수 있습니다.");return;}
    const detail={question,accepted:false,expandOnly:true};
    window.dispatchEvent(new CustomEvent("ai:home-question",{detail}));
    if(detail.accepted){setQuestion("");setNotice("");}
    else setNotice("챗봇 입력칸에 작성 중인 질문이 있거나 준비 중입니다. 잠시 후 다시 시도해 주세요.");
  }
  function submit(raw:string){
    if(!user){setNotice("로그인 후 질문하실 수 있습니다.");return;}
    const value=raw.trim();
    if(!value||value.length>1000)return;
    const detail={question:value,accepted:false};
    window.dispatchEvent(new CustomEvent("ai:home-question",{detail}));
    if(detail.accepted){setQuestion("");setNotice("");}
    else setNotice("현재 답변을 생성 중이거나 챗봇을 준비 중입니다. 잠시 후 다시 시도해 주세요.");
  }
  return <section className={styles.hero} aria-labelledby="home-question-title">
    <h1 id="home-question-title">무엇이 궁금하신가요?</h1>
    <p className={styles.description} style={{ textAlign: "center" }}><span style={{ display: "inline" }}><Image
  src="/spring-icon.svg"
  unoptimized
  alt=""
  width={16}
  height={16}
  style={{
    display: "inline-block",
    verticalAlign: "middle",
    marginRight: "5px",
  }}
/><a href="http://docs.spring.io/spring-framework/reference" target="_blank" rel="noopener noreferrer" style={{ color: "inherit", textDecoration: "underline", textUnderlineOffset: "4px", textDecorationThickness: "1px", textDecorationSkipInk: "none" }}>Spring 공식 문서</a>를 기반으로 답변해 드립니다.</span></p>
    <div className={styles.questionArea}>
      <form className={styles.form} onSubmit={e=>{e.preventDefault();submit(question);}}>
        <textarea rows={2} maxLength={1000} value={user?question:""} readOnly={!user} onChange={e=>{setQuestion(e.target.value);setNotice("");}} onFocus={()=>setIsFocused(true)} onBlur={()=>setIsFocused(false)} placeholder={!user&&isFocused?"질문하려면 로그인이 필요합니다.":"Spring Security의 인증 과정은 어떻게 동작하나요?"} aria-label="Spring AI 질문" onKeyDown={e=>{if(e.key==="Enter"&&!e.shiftKey&&!e.nativeEvent.isComposing&&e.keyCode!==229){e.preventDefault();submit(question);}}}/>
        <div className={styles.actions}><button className={styles.expandChat} type="button" onClick={expand} aria-label="챗봇 확대" title="챗봇 확대"><Maximize2 size={19}/></button><button className={styles.send} type="submit" disabled={!user||!question.trim()} aria-label="질문 전송"><ArrowUp size={20}/></button></div>
      </form>
      {notice&&<p className={styles.notice} role="status">{notice}</p>}
    </div>
  </section>;
}
