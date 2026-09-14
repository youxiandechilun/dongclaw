import { afterEach, describe, expect, it, vi } from "vitest";

function jsonResponse(status: number, data: unknown): Response {
  return new Response(JSON.stringify(data), { status, headers: { "Content-Type": "application/json" } });
}

describe("管理员访问令牌刷新", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    sessionStorage.clear();
  });

  it("普通接口 401 时刷新一次并使用新令牌重试", async () => {
    vi.resetModules();
    const authorizationHeaders: string[] = [];
    let capabilityRequests = 0;
    const fetchMock = vi.fn(async (input: RequestInfo | URL): Promise<Response> => {
      const request = input instanceof Request ? input : new Request(input);
      const path = new URL(request.url).pathname;
      if (path === "/api/admin/v1/auth/refresh") {
        return jsonResponse(200, {
          code: "COMMON_SUCCESS",
          data: {
            administratorId: "01ADMIN0000000000000000000",
            displayName: "测试管理员",
            accessToken: "fresh-token",
            expiresAt: "2026-08-16T20:00:00+08:00",
          },
        });
      }
      if (path === "/api/admin/v1/system/capabilities") {
        capabilityRequests += 1;
        authorizationHeaders.push(request.headers.get("Authorization") ?? "");
        return capabilityRequests === 1 ? jsonResponse(401, { code: "AUTH_UNAUTHORIZED" }) : jsonResponse(200, { code: "COMMON_SUCCESS", data: [] });
      }
      throw new Error(`测试收到未预期请求：${path}`);
    });
    vi.stubGlobal("fetch", fetchMock);
    document.cookie = "DONGCLAW_ADMIN_CSRF=test-csrf; path=/";
    const session = await import("@/api/core/session");
    session.setAccessToken("expired-token");
    const { api } = await import("@/api/core/http");

    const result = await api.GET("/api/admin/v1/system/capabilities");

    expect(result.response.status).toBe(200);
    expect(capabilityRequests).toBe(2);
    expect(authorizationHeaders).toEqual(["Bearer expired-token", "Bearer fresh-token"]);
    expect(session.getAccessToken()).toBe("fresh-token");
    const refreshRequest = fetchMock.mock.calls
      .map(([input]) => (input instanceof Request ? input : new Request(input)))
      .find((request) => new URL(request.url).pathname === "/api/admin/v1/auth/refresh");
    expect(refreshRequest?.headers.get("X-CSRF-Token")).toBe("test-csrf");
  });
});
