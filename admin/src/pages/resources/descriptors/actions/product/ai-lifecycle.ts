import { api } from "@/api/core/http";
import type { ResourceAction } from "../../../display";
import { ensureAction, required, requireRow } from "../core/shared";
import { connectionOptions } from "../core/options";
import type { PageActionMap } from "../core/types";

function connectionAction(
  endpoint: "validate" | "publish" | "disable" | "restore-as-draft",
  label: string,
  statuses: readonly string[],
  tone: ResourceAction["tone"],
): ResourceAction {
  return {
    key: `connection-${endpoint}`,
    label,
    description:
      endpoint === "validate"
        ? "真实访问供应商校验鉴权、协议和最小模型能力。"
        : endpoint === "publish"
          ? "发布连接配置，使其可以被模型和路由使用。"
          : endpoint === "disable"
            ? "停止新任务继续使用该连接，后端会检查必要场景依赖。"
            : "从历史连接复制非敏感字段并创建新草稿。",
    recovery: endpoint === "disable" ? "可从历史版本恢复为新草稿，重新校验后发布。" : "历史配置始终保留，不会改写已创建任务的连接版本。",
    tone,
    fields: [],
    visible: (row) => statuses.includes(row.status ?? ""),
    confirmationText: tone === "danger" ? (row) => row?.id : undefined,
    async execute(_values, row) {
      const configurationId = requireRow(row).id;
      const result =
        endpoint === "validate"
          ? await api.POST("/api/admin/v1/ai-service-connections/{configurationId}/validate", { params: { path: { configurationId } } })
          : endpoint === "publish"
            ? await api.POST("/api/admin/v1/ai-service-connections/{configurationId}/publish", { params: { path: { configurationId } } })
            : endpoint === "disable"
              ? await api.POST("/api/admin/v1/ai-service-connections/{configurationId}/disable", { params: { path: { configurationId } } })
              : await api.POST("/api/admin/v1/ai-service-connections/{configurationId}/restore-as-draft", { params: { path: { configurationId } } });
      ensureAction(result, `${label}失败。`);
    },
  };
}

function modelAction(endpoint: "validate" | "enable" | "disable", label: string, statuses: readonly string[], tone: ResourceAction["tone"]): ResourceAction {
  return {
    key: `model-${endpoint}`,
    label,
    description: endpoint === "validate" ? "使用真实连接执行模型能力测试，保存供应商结果。" : endpoint === "enable" ? "允许模型进入新任务的场景路由。" : "停止新任务路由到该模型。",
    recovery: endpoint === "disable" ? "修复并重新校验后可以再次启用。" : "测试记录和模型版本保留，可停用阻止新任务。",
    tone,
    fields: [],
    visible: (row) => statuses.includes(row.status ?? ""),
    confirmationText: tone === "danger" ? (row) => row?.id : undefined,
    async execute(_values, row) {
      const modelId = requireRow(row).id;
      const result =
        endpoint === "validate"
          ? await api.POST("/api/admin/v1/models/{modelId}/validate", { params: { path: { modelId } } })
          : endpoint === "enable"
            ? await api.POST("/api/admin/v1/models/{modelId}/enable", { params: { path: { modelId } } })
            : await api.POST("/api/admin/v1/models/{modelId}/disable", { params: { path: { modelId } } });
      ensureAction(result, `${label}失败。`);
    },
  };
}

function publishAction(kind: "route" | "rule" | "price", label: string): ResourceAction {
  return {
    key: `publish-${kind}`,
    label,
    description:
      kind === "route"
        ? "发布场景路由，后续新任务将记录并使用该路由版本。"
        : kind === "rule"
          ? "发布用户积分规则，后续任务按新版本预留和结算积分。"
          : "发布成本参考价，供后续用量成本核算使用。",
    recovery: "已创建任务继续保留原配置版本；调整时创建新版本。",
    tone: "danger",
    fields: [],
    visible: (row) => row.status === "DRAFT" || row.status === "READY_TO_PUBLISH",
    confirmationText: (row) => row?.id,
    async execute(_values, row) {
      const id = requireRow(row).id;
      const result =
        kind === "route"
          ? await api.POST("/api/admin/v1/scene-routes/{routeId}/publish", { params: { path: { routeId: id } } })
          : kind === "rule"
            ? await api.POST("/api/admin/v1/point-billing-rules/{ruleId}/publish", { params: { path: { ruleId: id } } })
            : await api.POST("/api/admin/v1/model-price-versions/{priceVersionId}/publish", { params: { path: { priceVersionId: id } } });
      ensureAction(result, `${label}失败。`);
    },
  };
}

const disablePrice: ResourceAction = {
  key: "disable-price",
  label: "停用参考价",
  description: "停止该成本参考价继续用于新的成本估算。",
  recovery: "历史用量的成本依据保留；需要调整时创建新的价格版本。",
  tone: "danger",
  fields: [],
  visible: (row) => row.status === "ACTIVE",
  confirmationText: (row) => row?.id,
  async execute(_values, row) {
    const priceVersionId = requireRow(row).id;
    ensureAction(await api.POST("/api/admin/v1/model-price-versions/{priceVersionId}/disable", { params: { path: { priceVersionId } } }), "成本参考价停用失败。");
  },
};

const synchronizeConnection: ResourceAction = {
  key: "synchronize-connection",
  label: "同步指定连接",
  description: "真实调用上游同步余额、模型目录和用量记录；连接或凭据无效时会显示后端错误。",
  recovery: "同步失败不会用固定余额覆盖旧快照；修复连接后可再次同步。",
  tone: "warning",
  fields: [{ key: "connectionId", label: "AI 服务连接", placeholder: "选择需要同步的连接", type: "select", required: true, loadOptions: () => connectionOptions("connection") }],
  visible: (row) => row.status === "ACTIVE",
  async initialValues(row) {
    return new Map(row?.actionData ?? []);
  },
  async execute(values) {
    const connectionId = required(values, "connectionId", "AI 服务连接");
    ensureAction(
      await api.POST("/api/admin/v1/ai-service-connections/{connectionId}/synchronize", { params: { path: { connectionId } } }),
      "AI 服务连接同步失败。",
    );
  },
};

export const aiLifecycleActionMap: PageActionMap = {
  "ai-services": {
    connections: {
      rowActions: [
        connectionAction("validate", "真实校验", ["DRAFT", "ERROR"], "primary"),
        connectionAction("publish", "发布连接", ["READY_TO_PUBLISH"], "danger"),
        connectionAction("disable", "停用连接", ["ACTIVE"], "danger"),
        connectionAction("restore-as-draft", "恢复为新草稿", ["ACTIVE", "DISABLED", "ERROR"], "warning"),
        synchronizeConnection,
      ],
    },
    models: {
      rowActions: [
        modelAction("validate", "真实能力测试", ["DRAFT", "ERROR"], "primary"),
        modelAction("enable", "启用模型", ["READY_TO_PUBLISH"], "danger"),
        modelAction("disable", "停用模型", ["ACTIVE"], "danger"),
      ],
    },
    routes: { rowActions: [publishAction("route", "发布路由")] },
    rules: { rowActions: [publishAction("rule", "发布积分规则")] },
    prices: { rowActions: [publishAction("price", "发布参考价"), disablePrice] },
  },
  monitoring: { summary: { actions: [synchronizeConnection] } },
};
