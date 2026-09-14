import { api } from "@/api/core/http";
import { ApiError, unwrap } from "@/api/core/errors";
import { getCsrfToken } from "@/api/core/session";
import type { components } from "@/api/generated/schema";

export type AdminLoginRequest = components["schemas"]["com.dongclaw.backend.module.auth.model.request.AdminLoginRequest"];
export type AdminSession = components["schemas"]["com.dongclaw.backend.module.auth.model.response.AdminSessionResponse"];
export type Capability = components["schemas"]["com.dongclaw.backend.module.system.model.SystemMetadataModels.Capability"];
export type Dictionary = components["schemas"]["com.dongclaw.backend.module.system.model.SystemMetadataModels.Dictionary"];

function assertHttpOk(status: number, message: string): void {
  if (status >= 400) {
    throw new ApiError({ status, code: "HTTP_ERROR", message });
  }
}

export async function login(body: AdminLoginRequest): Promise<AdminSession> {
  const result = await api.POST("/api/admin/v1/auth/login", { body });
  assertHttpOk(result.response.status, "管理员账户或密码不正确。");
  return unwrap(result.data, result.response.status);
}

export async function refresh(): Promise<AdminSession> {
  const csrfToken = getCsrfToken();
  if (!csrfToken) throw new ApiError({ status: 401, code: "AUTH_REQUIRED", message: "管理员会话不存在，请重新登录。" });
  const result = await api.POST("/api/admin/v1/auth/refresh", {
    headers: { "X-CSRF-Token": csrfToken },
  });
  assertHttpOk(result.response.status, "管理员会话已过期，请重新登录。");
  return unwrap(result.data, result.response.status);
}

export async function currentAdministrator(): Promise<AdminSession> {
  const result = await api.GET("/api/admin/v1/auth/me");
  assertHttpOk(result.response.status, "无法读取当前管理员信息。");
  return unwrap(result.data, result.response.status);
}

export async function capabilities(): Promise<readonly Capability[]> {
  const result = await api.GET("/api/admin/v1/system/capabilities");
  assertHttpOk(result.response.status, "无法读取后台功能能力。");
  return unwrap(result.data, result.response.status);
}

export async function dictionaries(): Promise<readonly Dictionary[]> {
  const result = await api.GET("/api/admin/v1/system/dictionaries");
  assertHttpOk(result.response.status, "无法读取后台状态字典。");
  return unwrap(result.data, result.response.status);
}

export async function logout(): Promise<void> {
  const result = await api.POST("/api/admin/v1/auth/logout");
  assertHttpOk(result.response.status, "退出登录失败。");
}

export async function logoutOthers(): Promise<void> {
  const result = await api.POST("/api/admin/v1/auth/logout-others");
  assertHttpOk(result.response.status, "退出其他登录失败。");
}
