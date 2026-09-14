import type { ActionField } from "../detail-types";
export { idempotencyKey } from "@/utils/idempotency";

export function required(values: ReadonlyMap<string, string>, key: string, label: string): string {
  const value = values.get(key)?.trim();
  if (!value) throw new Error(`请填写${label}。`);
  return value;
}

export function reasonField(): ActionField {
  return {
    key: "reason",
    label: "操作原因",
    placeholder: "请填写真实原因，将写入操作记录",
    type: "textarea",
    required: true,
  };
}
