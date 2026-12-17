import { LatestPosts } from "@/components/latest-posts";
import styles from "./home.module.css";

export default function Home() {
  return <main className={styles.home}><LatestPosts /></main>;
}
