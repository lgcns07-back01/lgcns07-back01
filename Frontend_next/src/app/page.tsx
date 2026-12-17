"use client";
import { useAuth } from "@/components/auth-context";
import { HomeQuestionForm } from "@/components/home-question-form";
import { LatestPosts } from "@/components/latest-posts";
import styles from "./home.module.css";

export default function Home() {
  const { user } = useAuth();
  return <main className={styles.home}>{user && <section className={styles.hero} aria-labelledby="home-title">
    <h1 id="home-title">무엇이 궁금하신가요?</h1>
    <p className={styles.description}>Spring 공식 문서를 기반으로 답변해 드립니다.</p>
    <HomeQuestionForm />
  </section>}<LatestPosts /></main>;
}
