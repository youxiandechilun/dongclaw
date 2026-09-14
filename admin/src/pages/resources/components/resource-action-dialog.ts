import { ApiError, describeError } from "@/api/core/errors";
import type { DisplayRow, ResourceAction, ResourceActionField, ResourceActionOption } from "../display";

export function confirmationText(action: ResourceAction | null, row?: DisplayRow): string {
  return action?.confirmationText?.(row)?.trim() ?? "";
}

export function missingFieldErrors(
  action: ResourceAction,
  values: ReadonlyMap<string, string>,
  files: ReadonlyMap<string, File>,
): ReadonlyMap<string, string> {
  const errors = new Map<string, string>();
  for (const field of action.fields) {
    const missing = field.type === "file"
      ? field.repeatable
        ? ![...files.keys()].some((key) => key.startsWith(`${field.key}::`))
        : !files.has(field.key)
      : !values.get(field.key)?.trim();
    if (field.required && missing) errors.set(field.key, `请填写${field.label}。`);
  }
  return errors;
}

export function apiFieldErrors(
  reason: unknown,
  fields: readonly ResourceActionField[],
): ReadonlyMap<string, string> {
  if (!(reason instanceof ApiError)) return new Map();
  const keys = new Set(fields.map((field) => field.key));
  const errors = new Map<string, string>();
  for (const item of reason.fields) {
    const source = item.field?.replaceAll("[", ".").replaceAll("]", "").split(".").filter(Boolean) ?? [];
    const key = [...source].reverse().find((candidate) => keys.has(candidate));
    if (key && !errors.has(key)) errors.set(key, item.message ?? reason.message);
  }
  return errors;
}

export function optionLoadMessage(field: ResourceActionField, reason?: unknown): string {
  if (reason) return `选项加载失败：${describeError(reason)}`;
  if (field.emptyText) return field.emptyText;
  const source = optionSource(field.key, field.label);
  return `暂无可选项。请先到${source}创建并发布可用配置，再返回重试。`;
}

export function optionsWithSavedValues(
  options: readonly ResourceActionOption[],
  savedValue: string,
  multiple?: boolean,
): readonly ResourceActionOption[] {
  const values = multiple ? savedValue.split("\n").filter(Boolean) : savedValue ? [savedValue] : [];
  const known = new Set(options.map((option) => option.value));
  const unavailable = values
    .filter((value) => !known.has(value))
    .map((value) => ({
      label: `${value}（已保存，当前不可选）`,
      value,
      description: "对应配置可能已停用或未发布，请重新选择后再提交。",
    }));
  return unavailable.length ? [...unavailable, ...options] : options;
}

function optionSource(key: string, label: string): string {
  if (/credential/i.test(key) || /凭据/.test(label)) return "系统管理 → 安全与风控 → 安全凭据";
  if (/agreement/i.test(key) || /协议/.test(label)) return "产品配置 → 协议与公告";
  if (/category/i.test(key) || /分类/.test(label)) return "产品配置 → Skill 大厅管理 → 分类与标签";
  if (/billingRule/i.test(key) || /积分规则/.test(label)) return "产品配置 → AI 服务配置 → 积分规则";
  if (/scene|route/i.test(key) || /场景/.test(label)) return "产品配置 → AI 服务配置 → 场景路由";
  if (/model/i.test(key) || /模型/.test(label)) return "产品配置 → AI 服务配置 → 模型目录";
  if (/connection/i.test(key) || /连接/.test(label)) return "产品配置 → AI 服务配置 → 服务连接";
  return "对应的上游配置页面";
}
