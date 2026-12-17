"use client";
import { ChevronDown, CircleUserRound, FileText, LogOut, Mail } from "lucide-react";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { Suspense, useEffect, useRef, useState } from "react";
import { JetBrains_Mono, Noto_Sans_KR } from "next/font/google";
import styles from "./site-header.module.css";
import { LoginModal } from "./login-modal";
import { getCurrentUser, type CurrentUser, type LoginResult } from "@/lib/signup";

const headerFont = Noto_Sans_KR({ subsets: ["latin"], weight: ["400", "500", "700"], display: "swap" });
const logoFont = JetBrains_Mono({ subsets: ["latin"], weight: "400", display: "swap" });

export function SiteHeader() {
  const router = useRouter();
  const pathname = usePathname();
  const [user, setUser] = useState<CurrentUser | null>(null);
  const [loadingUser, setLoadingUser] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const menuRef = useRef<HTMLDivElement>(null);
  const [loginOpen, setLoginOpen] = useState(false);

  useEffect(() => {
    if (!sessionStorage.getItem("accessToken")) return;
    const controller = new AbortController();
    setLoadingUser(true);
    getCurrentUser(controller.signal).then(setUser).catch(() => {
      if (!controller.signal.aborted) setUser(null);
    }).finally(() => { if (!controller.signal.aborted) setLoadingUser(false); });
    return () => controller.abort();
  }, []);

  useEffect(() => {
    if (!menuOpen) return;
    const closeOutside = (event: PointerEvent) => {
      if (!menuRef.current?.contains(event.target as Node)) setMenuOpen(false);
    };
    const closeEscape = (event: KeyboardEvent) => {
      if (event.key === "Escape") setMenuOpen(false);
    };
    document.addEventListener("pointerdown", closeOutside);
    document.addEventListener("keydown", closeEscape);
    return () => {
      document.removeEventListener("pointerdown", closeOutside);
      document.removeEventListener("keydown", closeEscape);
    };
  }, [menuOpen]);

  function onLogin(result: LoginResult) {
    setLoadingUser(true);
    getCurrentUser().then((currentUser) => {
      if (sessionStorage.getItem("accessToken") === result.accessToken) setUser(currentUser);
    }).catch(() => {
      if (!sessionStorage.getItem("accessToken")) setUser(null);
    }).finally(() => setLoadingUser(false));
  }

  function logout() {
    sessionStorage.removeItem("accessToken");
    setUser(null);
    setMenuOpen(false);
    if (pathname === "/mypage/posts") router.replace("/posts");
  }

  return (
    <header className={`${styles.header} ${headerFont.className}`}>
      <div className={styles.inner}>
        <Link href="/" className={styles.logo} aria-label="Spring AI 블로그 홈">
          <span className={`${styles.mark} ${logoFont.className}`} aria-hidden="true">{"</>"}</span>
          <span className={styles.logoText}><span className={styles.brand}>Spring AI 블로그</span><span className={styles.tagline}>Tech Blog</span></span>
        </Link>
        <nav className={styles.nav} aria-label="주 메뉴">
          <Suspense fallback={<Link href="/posts">게시글</Link>}>
            <PostsNavLink />
          </Suspense>
        </nav>
        <div className={styles.actions}>
          {user ? <>
            <Link className={styles.writeButton} href="/posts/new">새 글 작성</Link>
            <div className={styles.userMenu} ref={menuRef}>
              <button type="button" className={styles.userTrigger} title={`${user.nickname} 님`} aria-haspopup="menu" aria-expanded={menuOpen} onClick={() => setMenuOpen((open) => !open)}><CircleUserRound size={19} strokeWidth={1.75} aria-hidden="true" /><span className={styles.nickname}>{user.nickname} 님</span><span className={styles.chevron} aria-hidden="true"><ChevronDown size={16} strokeWidth={1.75} aria-hidden="true" /></span></button>
              {menuOpen && <div className={styles.dropdown} role="menu"><div role="presentation" style={{ display: "flex", alignItems: "center", gap: 8, padding: "10px 12px", borderBottom: "1px solid #e5e7eb", color: "#6b7280", fontSize: 12 }}><Mail size={16} strokeWidth={1.75} aria-hidden="true" style={{ flexShrink: 0 }} /><span title={user.email} style={{ overflowWrap: "anywhere", minWidth: 0 }}>{user.email}</span></div><Link href="/mypage/posts" role="menuitem" onClick={() => setMenuOpen(false)}><FileText size={16} strokeWidth={1.75} aria-hidden="true" />내 게시글</Link><button type="button" role="menuitem" onClick={logout}><LogOut size={16} strokeWidth={1.75} aria-hidden="true" />로그아웃</button></div>}
            </div>
          </> : loadingUser ? <span className={styles.loadingUser}>회원 정보 조회 중…</span> : <>
            <button type="button" className={styles.primary} onClick={() => setLoginOpen(true)} aria-haspopup="dialog" aria-expanded={loginOpen}>로그인</button>
          </>}
        </div>
      </div>
      {loginOpen && <LoginModal onClose={() => setLoginOpen(false)} onLogin={onLogin} />}
    </header>
  );
}

// "게시글" 메뉴: 지금 주소가 게시글 화면이면 "여기 있어요" 표시
// 주소(usePathname)를 읽는 부분만 따로 떼서 Suspense 안에 둬요 (Next 16 빌드 규칙)
function PostsNavLink() {
  const pathname = usePathname();
  const active = pathname === "/" || pathname.startsWith("/posts");

  return (
    <Link href="/posts" aria-current={active ? "page" : undefined}>
      게시글
    </Link>
  );
}




