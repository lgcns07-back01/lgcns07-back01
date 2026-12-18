"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";
import { login, signup, type LoginResult } from "@/lib/signup";
import styles from "./login-modal.module.css";

export function LoginModal({ onClose, onLogin }: { onClose: () => void; onLogin: (result: LoginResult) => void }) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [notice, setNotice] = useState("");
  const [errors, setErrors] = useState<Partial<Record<"email" | "password" | "passwordConfirm" | "nickname", string>>>({});
  const [mode, setMode] = useState<"login" | "signup" | "complete">("login");
  const [submitting, setSubmitting] = useState(false);
  const emailRef = useRef<HTMLInputElement>(null);
  const formRef = useRef<HTMLFormElement>(null);
  const requestRef = useRef<AbortController | null>(null);
  const signupMode = mode === "signup";
  const backdropPress = useRef(false);

  function validateField(field: "email" | "password" | "passwordConfirm" | "nickname", value: string): string | undefined {
    if (field === "email") {
      if (!value.trim()) return "이메일을 입력해 주세요.";
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value.trim())) return "올바른 이메일 형식으로 입력해 주세요.";
    }
    if (field === "password") {
      if (!value.trim()) return "비밀번호를 입력해 주세요.";
      if (signupMode && value.length < 8) return "8자 이상 입력해 주세요.";
    }
    if (field === "passwordConfirm" && signupMode) {
      if (!value) return "비밀번호를 다시 입력해 주세요.";
      const password = (formRef.current?.elements.namedItem("password") as HTMLInputElement | null)?.value ?? "";
      if (value !== password) return "비밀번호가 일치하지 않습니다.";
    }
    if (field === "nickname" && signupMode) {
      if (!value.trim()) return "닉네임을 입력해 주세요.";
      if (value.trim().length > 32) return "32자 이하로 입력해 주세요.";
    }
  }

  function validateOnBlur(field: "email" | "password" | "passwordConfirm" | "nickname", value: string) {
    if (!signupMode) return;
    setErrors((current) => ({ ...current, [field]: validateField(field, value) }));
  }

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

  useEffect(() => {
    if (mode === "login") emailRef.current?.focus();
  }, [mode]);

  function switchMode() {
    if (submitting) return;
    formRef.current?.reset();
    setMode(mode === "login" ? "signup" : "login");
    setNotice("");
    setErrors({});
    emailRef.current?.focus();
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (requestRef.current) return;
    const form = event.currentTarget;
    const values = new FormData(form);
    const input = {
      email: String(values.get("email") ?? "").trim(),
      password: String(values.get("password") ?? ""),
      nickname: String(values.get("nickname") ?? "").trim(),
    };
    const passwordConfirm = String(values.get("passwordConfirm") ?? "");
    const nextErrors: typeof errors = {
      email: validateField("email", input.email),
      password: validateField("password", input.password),
      ...(signupMode ? { passwordConfirm: validateField("passwordConfirm", passwordConfirm), nickname: validateField("nickname", input.nickname) } : {}),
    };
    setErrors(nextErrors);
    if (Object.values(nextErrors).some(Boolean)) return;
    const controller = new AbortController();
    requestRef.current = controller;
    setSubmitting(true);
    setNotice("");
    try {
      if (signupMode) {
        await signup(input, controller.signal);
      } else {
        const result = await login({ email: input.email, password: input.password }, controller.signal);
        sessionStorage.setItem("accessToken", result.accessToken);
        onLogin(result);
      }
      if (controller.signal.aborted) return;
      if (!signupMode) {
        onClose();
        return;
      }
      form.reset();
      setErrors({});
      setMode("complete");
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
        <button type="button" className={styles.close} onClick={onClose} aria-label={`${signupMode ? "회원가입" : "로그인"} 모달 닫기`}><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden="true"><path d="M5 5l14 14M19 5 5 19" /></svg></button>
        {mode === "complete" ? (
          <div className={styles.complete}>
            <svg className={styles.completeIcon} width="52" height="52" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true"><circle cx="12" cy="12" r="10"/><path d="m7 12 3 3 7-7" strokeLinecap="round" strokeLinejoin="round"/></svg>
            <h2 id="login-title" role="status">회원가입이 완료되었습니다.</h2>
            <p id="login-description">가입하신 계정으로 로그인해 주세요.</p>
            <button type="button" className={styles.submit} onClick={switchMode} autoFocus>로그인하기</button>
          </div>
        ) : <>
        <div className={styles.intro}>
          <h2 id="login-title">{signupMode ? "회원가입" : "로그인"}</h2>
          <p id="login-description">{signupMode ? "계정 정보를 입력하고 함께 시작하세요." : "이메일과 비밀번호로 로그인하세요."}</p>
        </div>
        <form ref={formRef} className={styles.form} onSubmit={submit} aria-busy={submitting} noValidate>
          <div className={styles.fields}>
            <label className={styles.field} htmlFor="login-email"><span className={styles.labelRow}>이메일 {errors.email && <span id="email-error" className={styles.fieldError}>{errors.email}</span>}</span>
              <input ref={emailRef} id="login-email" name="email" type="email" autoComplete="email" required autoFocus disabled={submitting} aria-invalid={!!errors.email} aria-describedby={errors.email ? "email-error" : undefined} onBlur={(event) => validateOnBlur("email", event.target.value)} />
            </label>
            <label className={styles.field} htmlFor="login-password"><span className={styles.labelRow}>비밀번호 {errors.password && <span id="password-error" className={styles.fieldError}>{errors.password}</span>}</span>
              <input id="login-password" name="password" type="password" autoComplete={signupMode ? "new-password" : "current-password"} minLength={signupMode ? 8 : undefined} required disabled={submitting} aria-invalid={!!errors.password} aria-describedby={errors.password ? "password-error" : undefined} onBlur={(event) => validateOnBlur("password", event.target.value)} />
            </label>
            {signupMode && <label className={styles.field} htmlFor="signup-password-confirm"><span className={styles.labelRow}>비밀번호 확인 {errors.passwordConfirm && <span id="password-confirm-error" className={styles.fieldError}>{errors.passwordConfirm}</span>}</span>
              <input id="signup-password-confirm" name="passwordConfirm" type="password" autoComplete="new-password" required disabled={submitting} aria-invalid={!!errors.passwordConfirm} aria-describedby={errors.passwordConfirm ? "password-confirm-error" : undefined} onBlur={(event) => validateOnBlur("passwordConfirm", event.target.value)} />
            </label>}
            {signupMode && <label className={styles.field} htmlFor="signup-nickname"><span className={styles.labelRow}>닉네임 {errors.nickname && <span id="nickname-error" className={styles.fieldError}>{errors.nickname}</span>}</span>
              <input id="signup-nickname" name="nickname" type="text" autoComplete="nickname" maxLength={32} required disabled={submitting} aria-invalid={!!errors.nickname} aria-describedby={errors.nickname ? "nickname-error" : undefined} onBlur={(event) => validateOnBlur("nickname", event.target.value)} />
            </label>}
          </div>
          <div className={styles.actions}>
            <button type="submit" className={styles.submit} disabled={submitting}>{submitting ? (signupMode ? "가입 중…" : "로그인 중…") : signupMode ? "회원가입" : "로그인"}</button>
            {notice && <p className={styles.notice} role="status">{notice}</p>}
            <p className={styles.signup}>{signupMode ? "이미 계정이 있나요?" : "아직 계정이 없나요?"} <button type="button" onClick={switchMode} disabled={submitting}>{signupMode ? "로그인" : "회원가입"}</button></p>
          </div>
        </form>
        </>}
      </div>
    </dialog>
  );
}
