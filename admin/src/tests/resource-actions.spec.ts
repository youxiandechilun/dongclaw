import { describe, expect, it } from "vitest";
import { resourceDefinitions } from "@/pages/resources/resource-definitions";

describe("资源页真实操作配置", () => {
  it("每个声明的主操作都有可执行实现", () => {
    for (const definition of Object.values(resourceDefinitions)) {
      if (!definition?.primaryAction) continue;
      const actions = definition.views.flatMap((view) => view.actions ?? []);
      expect(
        actions.some((action) => action.label === definition.primaryAction),
        `${definition.key} 缺少主操作 ${definition.primaryAction}`,
      ).toBe(true);
    }
  });

  it("同一视图的操作键不重复", () => {
    for (const definition of Object.values(resourceDefinitions)) {
      if (!definition) continue;
      for (const view of definition.views) {
        const keys = [...(view.actions ?? []), ...(view.rowActions ?? [])].map((action) => action.key);
        expect(new Set(keys).size, `${definition.key}/${view.key} 存在重复操作键`).toBe(keys.length);
      }
    }
  });

  it("危险操作提供二次确认", () => {
    for (const definition of Object.values(resourceDefinitions)) {
      if (!definition) continue;
      for (const view of definition.views) {
        for (const action of [...(view.actions ?? []), ...(view.rowActions ?? [])]) {
          if (action.tone !== "danger") continue;
          expect(action.confirmationText, `${definition.key}/${view.key}/${action.key} 缺少二次确认`).toBeTypeOf("function");
        }
      }
    }
  });

  it("每个下拉框都声明静态选项或真实加载函数", () => {
    for (const definition of Object.values(resourceDefinitions)) {
      if (!definition) continue;
      for (const view of definition.views) {
        for (const action of [...(view.actions ?? []), ...(view.rowActions ?? [])]) {
          for (const field of action.fields.filter((item) => item.type === "select")) {
            const configured = Boolean(field.options?.length) || typeof field.loadOptions === "function";
            expect(
              configured,
              `${definition.key}/${view.key}/${action.key}/${field.key} 没有选项来源`,
            ).toBe(true);
          }
        }
      }
    }
  });
});
