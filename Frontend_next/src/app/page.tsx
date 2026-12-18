import { LatestPosts } from "@/components/latest-posts";
import { HomeQuestion } from "@/components/home-question";
import styles from "./home.module.css";

export default function Home() {
  return <main className={styles.home}><HomeQuestion /><LatestPosts /></main>;
}
