export type SignupInput = { email: string; password: string; nickname: string };
export type SignupUser = { id: number; email: string; nickname: string };

const errors: Record<string, string> = {
  INVALID_INPUT: "입력 정보를 확인해 주세요.",
  DUPLICATE_EMAIL: "이미 사용 중인 이메일이에요.",
  DUPLICATE_NICKNAME: "이미 사용 중인 닉네임이에요.",
};

// API 서버가 준비되면 NEXT_PUBLIC_AUTH_API_URL에 서버 주소를 설정합니다.
export async function signup(input: SignupInput, signal?: AbortSignal): Promise<SignupUser> {
  const baseUrl = process.env.NEXT_PUBLIC_AUTH_API_URL;
  if (!baseUrl) throw new Error("회원가입 기능을 준비하고 있어요. 입력한 정보는 전송되지 않았어요.");

  const response = await fetch(`${baseUrl.replace(/\/$/, "")}/api/auth/signup`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(input),
    signal,
  });
  const data = await response.json().catch(() => null);
  if (response.status !== 201) {
    const code = data?.error?.code ?? data?.code ?? data?.error;
    throw new Error(errors[code] ?? "회원가입에 실패했어요. 잠시 후 다시 시도해 주세요.");
  }
  if (typeof data?.id !== "number" || typeof data?.email !== "string" || typeof data?.nickname !== "string") {
    throw new Error("가입 결과를 확인하지 못했어요. 로그인하거나 잠시 후 다시 확인해 주세요.");
  }
  return data;
}
