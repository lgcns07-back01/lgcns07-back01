"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useState } from "react";
import { JetBrains_Mono, Noto_Sans_KR } from "next/font/google";
import styles from "./site-header.module.css";
import { LoginModal } from "./login-modal";

const headerFont = Noto_Sans_KR({ subsets: ["latin"], weight: ["400", "500", "700"], display: "swap" });
const logoFont = JetBrains_Mono({ subsets: ["latin"], weight: "400", display: "swap" });

type HeaderProps =
  | { user?: null; onLogout?: never }
  | { user: { nickname: string }; onLogout: () => void | Promise<void> };

export function SiteHeader({ user = null, onLogout }: HeaderProps) {
  const pathname = usePathname();
  const [loggingOut, setLoggingOut] = useState(false);
  const [error, setError] = useState("");
  const [loginOpen, setLoginOpen] = useState(false);

  async function logout() {
    if (!onLogout || loggingOut) return;
    setLoggingOut(true);
    setError("");
    try { await onLogout(); }
    catch { setError("로그아웃하지 못했어요. 다시 시도해 주세요."); }
    finally { setLoggingOut(false); }
  }

  return (
    <header className={`${styles.header} ${headerFont.className}`}>
      <div className={styles.inner}>
        <Link href="/posts" className={styles.logo} aria-label="Spring AI 블로그 게시글 홈">
          <span className={`${styles.mark} ${logoFont.className}`} aria-hidden="true">{"</>"}</span>
          <span className={styles.logoText}><span className={styles.brand}>Spring AI 블로그</span><span className={styles.tagline}>Tech Blog</span></span>
        </Link>
        <nav className={styles.nav} aria-label="주 메뉴">
          <Link href="/posts" aria-current={pathname === "/" || pathname.startsWith("/posts") ? "page" : undefined}>게시글</Link>
          <Link href="/chat" aria-current={pathname.startsWith("/chat") ? "page" : undefined}>AI 챗봇</Link>
        </nav>
        <div className={styles.actions}>
          {user ? <>
            <span className={styles.nickname} title={`${user.nickname} 님`}>{user.nickname} 님</span>
            <Link className={styles.primary} href="/posts/new">글 작성</Link>
            <button className={styles.outline} onClick={logout} disabled={loggingOut}>{loggingOut ? "로그아웃 중…" : "로그아웃"}</button>
          </> : <>
            <button type="button" className={styles.primary} onClick={() => setLoginOpen(true)} aria-haspopup="dialog" aria-expanded={loginOpen}>로그인</button>
          </>}
        </div>
      </div>
      {error && <p className={styles.error} role="alert">{error}</p>}
      {loginOpen && <LoginModal onClose={() => setLoginOpen(false)} />}
    </header>
  );
}
