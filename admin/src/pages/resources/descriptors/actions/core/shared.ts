import { ApiError, unwrap, type ApiEnvelope } from "@/api/core/errors";
import type { DisplayRow } from "../../../display";
export { idempotencyKey } from "@/utils/idempotency";

export interface ActionApiResult<T> {
  readonly data?: ApiEnvelope<T>;
  readonly response: Response;
}

export function required(values: ReadonlyMap<string, string>, key: string, label: string): string {
  const value = values.get(key)?.trim();
  if (!value) throw new Error(`请填写${label}。`);
  return value;
}

export function optional(values: ReadonlyMap<string, string>, key: string): string | undefined {
  return values.get(key)?.trim() || undefined;
}

export function numberValue(values: ReadonlyMap<string, string>, key: string, label: string): number {
  const raw = required(values, key, label);
  const value = Number(raw);
  if (!Number.isFinite(value)) throw new Error(`${label}必须是有效数字。`);
  return value;
}

export function optionalNumber(values: ReadonlyMap<string, string>, key: string): number | undefined {
  const raw = optional(values, key);
  if (raw === undefined) return undefined;
  const value = Number(raw);
  if (!Number.isFinite(value)) throw new Error(`${key}必须是有效数字。`);
  return value;
}

export function booleanValue(values: ReadonlyMap<string, string>, key: string): boolean {
  return values.get(key) === "true";
}

export function csv(values: ReadonlyMap<string, string>, key: string): string[] {
  return (values.get(key) ?? "")
    .split(/[，,\n]/)
    .map((item) => item.trim())
    .filter(Boolean);
}

export function dateTime(values: ReadonlyMap<string, string>, key: string): string | undefined {
  const value = optional(values, key);
  return value ? `${value}T00:00:00+08:00` : undefined;
}

export function dateOnly(value?: string): string {
  return value?.slice(0, 10) ?? "";
}

export function generatedTechnicalKey(prefix: string): string {
  const random = crypto.getRandomValues(new Uint32Array(2));
  return `${prefix}_${Date.now().toString(36)}_${random[0]?.toString(36)}${random[1]?.toString(36)}`.toUpperCase();
}

export function requireRow(row: DisplayRow | undefined): DisplayRow {
  if (!row) throw new Error("未选择操作对象，请关闭对话框后重试。");
  return row;
}

export function ensureAction<T>(result: ActionApiResult<T>, message: string): T {
  if (!result.response.ok) {
    if (result.data) return unwrap(result.data, result.response.status);
    throw new ApiError({ status: result.response.status, code: "RESOURCE_ACTION_FAILED", message });
  }
  return unwrap(result.data, result.response.status);
}

export function reasonField() {
  return {
    key: "reason",
    label: "操作原因",
    placeholder: "填写真实业务原因，结果将写入管理员操作记录",
    type: "textarea" as const,
    required: true,
  };
}
