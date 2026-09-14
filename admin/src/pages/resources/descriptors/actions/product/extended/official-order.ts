import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../../display";
import { ensureAction, numberValue, requireRow } from "../../core/shared";
import type { PageActionMap } from "../../core/types";

type S = components["schemas"];
type Assistant = S["com.dongclaw.backend.module.assistant.model.response.official.OfficialAssistantResponse"];
type OrderUpdate = S["com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantOrderUpdateRequest"];

const updateOfficialOrder: ResourceAction = {
  key: "update-official-order",
  label: "调整客户端排序",
  description: "读取当前完整官方 dong虾清单后整批提交排序；任一版本冲突会使整批回滚。",
  recovery: "失败时不会保存部分排序；刷新列表后重新提交完整批次。",
  tone: "warning",
  fields: [{ key: "sortOrder", label: "新的排序值", placeholder: "例如 10", type: "number", required: true }],
  async initialValues(row) {
    const data = requireRow(row).actionData;
    if (!data) throw new Error("当前行缺少排序和版本信息，请刷新后重试。");
    return new Map(data);
  },
  async execute(values, row) {
    const selected = requireRow(row);
    const sortOrder = numberValue(values, "sortOrder", "排序值");
    if (!Number.isInteger(sortOrder)) throw new Error("排序值必须是整数。");
    const result = await api.GET("/api/admin/v1/official-assistants", {
      params: { query: { pageNo: 1, pageSize: 100, sortBy: "sortOrder", sortDirection: "ASC" } },
    });
    const page = ensureAction(result, "官方 dong虾完整清单加载失败。");
    const assistants: readonly Assistant[] = page.items ?? [];
    if (!assistants.some((item) => item.assistantId === selected.id)) throw new Error("所选官方 dong虾已不在当前清单中，请刷新页面。");
    if (assistants.some((item) => item.assistantId !== selected.id && item.sortOrder === sortOrder)) throw new Error("排序值与其他官方 dong虾重复，请填写唯一排序值。");
    const items = assistants.map((item) => ({
      assistantId: item.assistantId ?? "",
      sortOrder: item.assistantId === selected.id ? sortOrder : item.sortOrder,
      version: item.version ? Number(item.version) : undefined,
    }));
    if (items.some((item) => !item.assistantId || (item.version !== undefined && !Number.isSafeInteger(item.version)))) {
      throw new Error("完整清单缺少有效编号或版本，请刷新后重试。");
    }
    const body = { items } satisfies OrderUpdate;
    ensureAction(await api.PATCH("/api/admin/v1/official-assistants/order", { body }), "官方 dong虾排序更新失败。");
  },
};

export const officialOrderActionMap: PageActionMap = {
  "official-assistants": { assistants: { rowActions: [updateOfficialOrder] } },
};
