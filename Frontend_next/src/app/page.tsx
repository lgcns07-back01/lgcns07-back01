import { QuestionForm } from "@/components/question-form";

export default function Home() {
  return (
    <main className="home">
      <section className="hero" aria-labelledby="hero-title">
        <h1 id="hero-title"><span>Spring</span> 공식 문서, AI로 더 빠르게</h1>
        <p className="hero-description">궁금한 Spring 기능을 질문하고, 공식 문서를 기반으로 요약된 기술 글을 확인하세요.</p>
        <QuestionForm />
        <ul className="feature-list" aria-label="주요 기능">
          <li><Icon name="book" /><span>공식 문서 기반 답변</span></li>
          <li><Icon name="bolt" /><span>핵심만 요약</span></li>
          <li><Icon name="write" /><span>기술 블로그 자동 작성</span></li>
        </ul>
      </section>
      <section className="posts" aria-labelledby="posts-title">
        <div className="section-heading">
          <h2 id="posts-title">최신 게시글</h2>
          <button className="view-all" disabled title="게시글이 등록되면 전체 목록을 확인할 수 있어요.">전체보기 <span aria-hidden="true">→</span></button>
        </div>
        <div className="empty-posts">
          <div className="empty-icon"><Icon name="book" /></div>
          <h3>아직 등록된 게시글이 없어요</h3>
          <p>새로운 Spring 기술 글이 등록되면 이곳에서 확인할 수 있어요.</p>
        </div>
      </section>
    </main>
  );
}

function Icon({ name }: { name: "book" | "bolt" | "write" }) {
  return <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    {name === "book" && <><path d="M12 5.5C9 3.5 5.5 3 2 4.5v16c3.5-1.5 7-1 10 1 3-2 6.5-2.5 10-1v-16C18.5 3 15 3.5 12 5.5Z" /><path d="M12 5.5v16" /></>}
    {name === "bolt" && <path d="m13.5 2-11 12h8l-1 8 12-13h-8l1-7Z" />}
    {name === "write" && <><path d="M12 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7M7 7h3M7 11h2M7 16h2" /><path d="m12 15 1-4L20 4a1.8 1.8 0 0 1 2.5 2.5l-7 7-3.5 1.5ZM18 6l2.5 2.5" /></>}
  </svg>;
}
