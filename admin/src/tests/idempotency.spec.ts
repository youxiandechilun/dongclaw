import { describe, expect, it } from "vitest";
import { createActionValues, idempotencyKey, mergeActionValues } from "@/utils/idempotency";

describe("操作幂等键", () => {
  it("同一对话框内提交失败后复用原键", () => {
    const values = createActionValues([["reason", ""]]);
    const firstAttempt = idempotencyKey(values);
    values.set("reason", "重试原因");

    expect(idempotencyKey(values)).toBe(firstAttempt);
  });

  it("合并接口初始值时不覆盖隐藏键", () => {
    const values = createActionValues([["version", ""]]);
    const key = idempotencyKey(values);
    const merged = mergeActionValues(values, new Map([["version", "3"]]));

    expect(merged.get("version")).toBe("3");
    expect(idempotencyKey(merged)).toBe(key);
  });

  it("每次重新打开操作时生成新键", () => {
    expect(idempotencyKey(createActionValues([]))).not.toBe(idempotencyKey(createActionValues([])));
  });
});
