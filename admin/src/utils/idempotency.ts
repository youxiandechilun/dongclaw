export const IDEMPOTENCY_KEY_FIELD = "__idempotencyKey";

export function createActionValues(entries: Iterable<readonly [string, string]>): Map<string, string> {
  const values = new Map(entries);
  values.set(IDEMPOTENCY_KEY_FIELD, crypto.randomUUID());
  return values;
}

export function mergeActionValues(
  current: ReadonlyMap<string, string>,
  initial: ReadonlyMap<string, string>,
): Map<string, string> {
  const values = new Map(current);
  for (const [key, value] of initial) {
    if (key !== IDEMPOTENCY_KEY_FIELD) values.set(key, value);
  }
  return values;
}

export function idempotencyKey(values: ReadonlyMap<string, string>): string {
  const key = values.get(IDEMPOTENCY_KEY_FIELD)?.trim();
  if (!key) throw new Error("当前操作缺少幂等键，请关闭对话框后重试。");
  return key;
}
