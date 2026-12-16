import { QuestionForm } from "@/components/question-form";

export default function Home() {
  return (
    <main className="home">
      <section className="hero" aria-label="Spring 질문">
        <QuestionForm />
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

function Icon({ name }: { name: "book" }) {
  return <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    {name === "book" && <><path d="M12 5.5C9 3.5 5.5 3 2 4.5v16c3.5-1.5 7-1 10 1 3-2 6.5-2.5 10-1v-16C18.5 3 15 3.5 12 5.5Z" /><path d="M12 5.5v16" /></>}
  </svg>;
}
