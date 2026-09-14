import createClient, { type Middleware } from "openapi-fetch";
import type { paths } from "@/api/generated/schema";
import { unwrap } from "./errors";
import { clearAccessToken, getAccessToken, getCsrfToken, setAccessToken } from "./session";

const baseUrl = import.meta.env.VITE_API_BASE_URL || window.location.origin;
const refreshClient = createClient<paths>({ baseUrl, credentials: "include" });
const retryCopies = new WeakMap<Request, Request>();
let refreshInFlight: Promise<string> | null = null;

function isAuthenticationRequest(request: Request): boolean {
  const path = new URL(request.url).pathname;
  return path === "/api/admin/v1/auth/login" || path === "/api/admin/v1/auth/refresh";
}

async function refreshAccessToken(): Promise<string> {
  if (!refreshInFlight) {
    refreshInFlight = (async () => {
      const csrfToken = getCsrfToken();
      if (!csrfToken) throw new Error("管理员会话缺少 CSRF 凭据。");
      const result = await refreshClient.POST("/api/admin/v1/auth/refresh", {
        headers: { "X-CSRF-Token": csrfToken },
      });
      if (!result.response.ok) throw new Error("管理员会话刷新失败。");
      const session = unwrap(result.data, result.response.status);
      if (!session.accessToken) throw new Error("刷新响应缺少访问令牌。");
      setAccessToken(session.accessToken);
      return session.accessToken;
    })().finally(() => {
      refreshInFlight = null;
    });
  }
  return refreshInFlight;
}

function redirectToLogin(): void {
  clearAccessToken();
  if (window.location.pathname !== "/login") {
    const redirect = `${window.location.pathname}${window.location.search}`;
    window.location.assign(`/login?redirect=${encodeURIComponent(redirect)}`);
  }
}

const requestMiddleware: Middleware = {
  async onRequest({ request }) {
    const token = getAccessToken();
    if (token) request.headers.set("Authorization", `Bearer ${token}`);
    request.headers.set("Accept-Language", "zh-CN");
    request.headers.set("X-Client-Version", "admin-ui/0.1.0");
    request.headers.set("X-Request-Id", crypto.randomUUID());
    retryCopies.set(request, request.clone());
    return request;
  },
  async onResponse({ request, response }) {
    if (response.status !== 401 || isAuthenticationRequest(request)) return response;
    const retry = retryCopies.get(request);
    if (!retry) {
      redirectToLogin();
      return response;
    }
    try {
      const token = await refreshAccessToken();
      retry.headers.set("Authorization", `Bearer ${token}`);
      retry.headers.set("X-Request-Id", crypto.randomUUID());
      const retriedResponse = await fetch(retry);
      if (retriedResponse.status === 401) redirectToLogin();
      return retriedResponse;
    } catch {
      redirectToLogin();
    }
    return response;
  },
};

export const api = createClient<paths>({
  baseUrl,
  credentials: "include",
});

api.use(requestMiddleware);

/** 将后端返回的站内资源路径转换成当前 API 服务上的绝对地址。 */
export function resolveApiResourceUrl(path?: string | null): string | undefined {
  if (!path) return undefined;
  if (/^(?:https?:|data:|blob:)/i.test(path)) return path;
  return new URL(path, `${baseUrl.replace(/\/$/, "")}/`).toString();
}
