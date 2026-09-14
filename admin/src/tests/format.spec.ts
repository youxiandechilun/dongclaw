import { describe, expect, it } from "vitest";
import { unwrap } from "@/api/core/errors";
import { fallback, formatFen, formatInteger } from "@/utils/format";

describe("管理端展示格式", () => {
  it("金额严格按分转换为人民币元", () => {
    expect(formatFen("12345")).toBe("¥123.45");
    expect(formatFen("-5")).toBe("-¥0.05");
  });

  it("积分只添加千位分隔，不换算单位", () => {
    expect(formatInteger("1234567")).toBe("1,234,567");
  });

  it("空值统一显示暂不可用", () => {
    expect(fallback(undefined)).toBe("暂不可用");
    expect(formatFen(null)).toBe("暂不可用");
  });
});

describe("API 响应解包", () => {
  it("接受后端统一成功业务码", () => {
    expect(unwrap({ code: "COMMON_SUCCESS", data: { id: "ok" } })).toEqual({ id: "ok" });
  });
});
