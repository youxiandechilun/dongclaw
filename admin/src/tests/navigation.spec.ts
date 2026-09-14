import { describe, expect, it } from "vitest";
import { navigation } from "@/config/navigation";
import { resourceDefinitions } from "@/pages/resources/resource-definitions";

describe("管理员后台信息架构", () => {
  it("保持五个一级栏目和二十六个管理员页面", () => {
    expect(navigation).toHaveLength(5);
    expect(navigation.flatMap((group) => group.items)).toHaveLength(26);
  });

  it("导航路径和页面键不重复", () => {
    const items = navigation.flatMap((group) => group.items);
    expect(new Set(items.map((item) => item.key)).size).toBe(items.length);
    expect(new Set(items.map((item) => item.path)).size).toBe(items.length);
  });

  it("除仪表盘与后端缺口页外均存在真实资源定义", () => {
    const resourceItems = navigation.flatMap((group) => group.items).filter((item) => item.key !== "dashboard" && item.key !== "point-audit");
    expect(resourceItems.every((item) => resourceDefinitions[item.key]?.views.length)).toBe(true);
  });
});
