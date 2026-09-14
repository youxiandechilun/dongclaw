import type { components } from "@/api/generated/schema";

type ApiFieldError = components["schemas"]["com.dongclaw.backend.common.api.ApiFieldError"];

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly requestId?: string;
  readonly fields: readonly ApiFieldError[];

  constructor(options: { readonly status: number; readonly code: string; readonly message: string; readonly requestId?: string; readonly fields?: readonly ApiFieldError[] }) {
    super(options.message);
    this.name = "ApiError";
    this.status = options.status;
    this.code = options.code;
    this.requestId = options.requestId;
    this.fields = options.fields ?? [];
  }
}

export interface ApiEnvelope<T> {
  readonly code?: string;
  readonly message?: string;
  readonly data?: T;
  readonly errors?: readonly ApiFieldError[];
  readonly requestId?: string;
}

export function unwrap<T>(envelope: ApiEnvelope<T> | undefined, status = 200): T {
  if (envelope?.code !== undefined && envelope.code !== "COMMON_SUCCESS" && envelope.code !== "SUCCESS") {
    throw new ApiError({
      status,
      code: envelope.code,
      message: envelope.message ?? "请求未成功，请稍后重试。",
      requestId: envelope.requestId,
      fields: envelope.errors,
    });
  }
  if (envelope?.data === undefined) {
    throw new ApiError({
      status,
      code: "EMPTY_RESPONSE",
      message: "后端没有返回预期数据，请检查接口契约。",
      requestId: envelope?.requestId,
    });
  }
  return envelope.data;
}

export function describeError(error: unknown): string {
  if (error instanceof ApiError) {
    const requestHint = error.requestId ? `（请求编号：${error.requestId}）` : "";
    return `${error.message}${requestHint}`;
  }
  if (error instanceof Error) return error.message;
  return "请求失败，请检查网络和后端服务状态。";
}
