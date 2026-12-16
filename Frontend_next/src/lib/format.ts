// 날짜 글자를 화면용으로 바꾸기
// "2026-12-15T13:00:00" → "2026년 12월 15일"
export function formatDate(value: string) {
  const [year, month, day] = value.slice(0, 10).split("-");
  return `${year}년 ${Number(month)}월 ${Number(day)}일`;
}
