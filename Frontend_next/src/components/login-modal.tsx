"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";
import { signup } from "@/lib/signup";
import styles from "./login-modal.module.css";

export function LoginModal({ onClose }: { onClose: () => void }) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [notice, setNotice] = useState("");
  const [mode, setMode] = useState<"login" | "signup">("login");
  const [submitting, setSubmitting] = useState(false);
  const emailRef = useRef<HTMLInputElement>(null);
  const formRef = useRef<HTMLFormElement>(null);
  const requestRef = useRef<AbortController | null>(null);
  const signupMode = mode === "signup";
  const backdropPress = useRef(false);

  useEffect(() => {
    const dialog = dialogRef.current;
    const previousFocus = document.activeElement;
    const previousOverflow = document.body.style.overflow;
    dialog?.showModal();
    document.body.style.overflow = "hidden";
    return () => {
      requestRef.current?.abort();
      dialog?.close();
      document.body.style.overflow = previousOverflow;
      if (previousFocus instanceof HTMLElement) previousFocus.focus();
    };
  }, []);

  function switchMode() {
    if (submitting) return;
    formRef.current?.reset();
    setMode(signupMode ? "login" : "signup");
    setNotice("");
    emailRef.current?.focus();
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (requestRef.current) return;
    if (!signupMode) {
      setNotice("로그인 기능을 준비하고 있어요. 입력한 정보는 전송되지 않았어요.");
      return;
    }
    const form = event.currentTarget;
    const values = new FormData(form);
    const input = {
      email: String(values.get("email") ?? "").trim(),
      password: String(values.get("password") ?? ""),
      nickname: String(values.get("nickname") ?? "").trim(),
    };
    if (!input.email || !input.password.trim() || !input.nickname) {
      setNotice("이메일, 비밀번호, 닉네임을 모두 입력해 주세요.");
      return;
    }
    const controller = new AbortController();
    requestRef.current = controller;
    setSubmitting(true);
    setNotice("");
    try {
      await signup(input, controller.signal);
      if (controller.signal.aborted) return;
      form.reset();
      setMode("login");
      setNotice("회원가입이 완료됐어요. 로그인해 주세요.");
      emailRef.current?.focus();
    } catch (error) {
      if (!controller.signal.aborted) {
        setNotice(error instanceof TypeError ? "서버에 연결하지 못했어요. 잠시 후 다시 시도해 주세요." : error instanceof Error ? error.message : "회원가입에 실패했어요. 다시 시도해 주세요.");
      }
    } finally {
      if (!controller.signal.aborted) setSubmitting(false);
      requestRef.current = null;
    }
  }

  return (
    <dialog ref={dialogRef} className={styles.dialog} aria-labelledby="login-title" aria-describedby="login-description" onCancel={(event) => { event.preventDefault(); onClose(); }}
      onPointerDown={(event) => { backdropPress.current = event.target === event.currentTarget; }}
      onClick={(event) => { if (backdropPress.current && event.target === event.currentTarget) onClose(); backdropPress.current = false; }}>
      <div className={styles.card}>
        <button type="button" className={styles.close} onClick={onClose} aria-label={`${signupMode ? "회원가입" : "로그인"} 모달 닫기`}>닫기</button>
        <div className={styles.intro}>
          <h2 id="login-title">{signupMode ? "회원가입" : "로그인"}</h2>
          <p id="login-description">{signupMode ? "계정 정보를 입력하고 함께 시작하세요." : "이메일과 비밀번호로 로그인하세요."}</p>
        </div>
        <form ref={formRef} className={styles.form} onSubmit={submit} aria-busy={submitting}>
          <div className={styles.fields}>
            <label className={styles.field} htmlFor="login-email">이메일
              <input ref={emailRef} id="login-email" name="email" type="email" autoComplete="email" placeholder="name@example.com" required autoFocus disabled={submitting} onChange={() => setNotice("")} />
            </label>
            <label className={styles.field} htmlFor="login-password">비밀번호
              <input id="login-password" name="password" type="password" autoComplete={signupMode ? "new-password" : "current-password"} placeholder="비밀번호를 입력하세요" required disabled={submitting} onChange={() => setNotice("")} />
            </label>
            {signupMode && <label className={styles.field} htmlFor="signup-nickname">닉네임
              <input id="signup-nickname" name="nickname" type="text" autoComplete="nickname" placeholder="사용할 닉네임을 입력하세요" required disabled={submitting} onChange={() => setNotice("")} />
            </label>}
          </div>
          <div className={styles.actions}>
            <button type="submit" className={styles.submit} disabled={submitting}>{submitting ? "가입 중…" : signupMode ? "회원가입" : "로그인"}</button>
            {notice && <p className={styles.notice} role="status">{notice}</p>}
            <p className={styles.signup}>{signupMode ? "이미 계정이 있나요?" : "아직 계정이 없나요?"} <button type="button" onClick={switchMode} disabled={submitting}>{signupMode ? "로그인" : "회원가입"}</button></p>
          </div>
        </form>
      </div>
    </dialog>
  );
}
