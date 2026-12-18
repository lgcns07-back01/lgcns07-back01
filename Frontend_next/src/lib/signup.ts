export type SignupInput = { email: string; password: string; nickname: string };
export type SignupUser = { id: number; email: string; nickname: string };
export type LoginInput = { email: string; password: string };
export type LoginResult = { accessToken: string; accessTokenType: "Bearer"; accessTokenExpirationTime: number; email: string };
export type CurrentUser = { id: number; email: string; nickname: string; isAdmin: boolean };

type ApiSuccess<T> = { success: true; data: T; message: string | null };
type ApiFailure = { success: false; data: null; code: string; message: string };

const messages: Record<string, string> = {
  INVALID_INPUT: "입력값을 다시 확인해 주세요.",
  INVALID_JSON: "요청 형식이 올바르지 않습니다.",
  MISSING_PARAMETER: "필수 값이 누락되었습니다.",
  DUPLICATE_EMAIL: "이미 사용 중인 이메일입니다.",
  DUPLICATE_NICKNAME: "이미 사용 중인 닉네임입니다.",
  LOGIN_FAILED: "이메일 또는 비밀번호가 올바르지 않습니다.",
};

async function authRequest<T>(path: string, input: SignupInput | LoginInput, expectedStatus: number, signal?: AbortSignal): Promise<T> {
  const baseUrl = process.env.NEXT_PUBLIC_AUTH_API_URL;
  if (!baseUrl) throw new Error("인증 기능을 준비하고 있어요. 입력한 정보는 전송되지 않았어요.");
  const response = await fetch(`${baseUrl.replace(/\/$/, "")}${path}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(input),
    signal,
  });
  const result = (await response.json().catch(() => null)) as ApiSuccess<T> | ApiFailure | T | null;
  const envelope = result && typeof result === "object" && "success" in result
    ? result as ApiSuccess<T> | ApiFailure
    : null;
  if (!response.ok || envelope?.success === false) {
    const error = result as { code?: string; message?: string } | null;
    throw new Error(messages[error?.code ?? ""] ?? error?.message ?? "요청에 실패했습니다. 다시 시도해 주세요.");
  }
  const data = result && typeof result === "object" && "data" in result ? result.data : result;
  if (response.status !== expectedStatus || !data || typeof data !== "object") {
    throw new Error("서버 응답을 확인하지 못했어요. 잠시 후 다시 시도해 주세요.");
  }
  return data as T;
}

export async function signup(input: SignupInput, signal?: AbortSignal): Promise<SignupUser> {
  const data = await authRequest<SignupUser>("/api/auth/signup", input, 201, signal);
  if (typeof data.id !== "number" || typeof data.email !== "string" || typeof data.nickname !== "string") {
    throw new Error("가입 결과를 확인하지 못했어요. 로그인하거나 잠시 후 다시 확인해 주세요.");
  }
  return data;
}

export async function login(input: LoginInput, signal?: AbortSignal): Promise<LoginResult> {
  const data = await authRequest<LoginResult>("/api/auth/login", input, 200, signal);
  if (typeof data.accessToken !== "string" || !data.accessToken || data.accessTokenType !== "Bearer" || typeof data.accessTokenExpirationTime !== "number" || typeof data.email !== "string") {
    throw new Error("로그인 결과를 확인하지 못했어요. 잠시 후 다시 시도해 주세요.");
  }
  return data;
}

export async function getCurrentUser(signal?: AbortSignal): Promise<CurrentUser> {
  const baseUrl = process.env.NEXT_PUBLIC_AUTH_API_URL;
  if (!baseUrl) throw new Error("인증 서버가 아직 연결되지 않았어요.");
  const token = sessionStorage.getItem("accessToken");
  if (!token) throw new Error("로그인이 필요합니다.");
  const response = await fetch(`${baseUrl.replace(/\/$/, "")}/api/user/me`, {
    method: "GET",
    headers: { Authorization: `Bearer ${token}` },
    signal,
  });
  const result = (await response.json().catch(() => null)) as ApiSuccess<CurrentUser> | ApiFailure | CurrentUser | null;
  const envelope = result && "success" in result ? result : null;
  if (!response.ok || envelope?.success === false) {
    if (response.status === 401 && !signal?.aborted && sessionStorage.getItem("accessToken") === token) sessionStorage.removeItem("accessToken");
    const error = result as { code?: string; message?: string } | null;
    throw new Error(error?.message || messages[error?.code ?? ""] || "회원 정보를 불러오지 못했어요.");
  }
  const data = result && typeof result === "object" && "data" in result ? result.data : result;
  if (response.status !== 200 || !data || !("id" in data) || typeof data.id !== "number" || typeof data.email !== "string" || typeof data.nickname !== "string") {
    throw new Error("회원 정보를 확인하지 못했어요.");
  }
  return { ...data, isAdmin: data.isAdmin === true };
}

