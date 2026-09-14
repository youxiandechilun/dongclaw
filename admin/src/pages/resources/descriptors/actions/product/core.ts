import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../display";
import { ensureAction, idempotencyKey, optionalNumber, required, requireRow } from "../core/shared";
import { dataOf } from "../../helpers";
import type { PageActionMap } from "../core/types";

type S = components["schemas"];
type CategoryCreate = S["com.dongclaw.backend.module.skill.model.request.admin.SkillCategoryCreateRequest"];
type SkillCategory = S["com.dongclaw.backend.module.skill.model.response.AdminSkillResponses.Category"];
type SceneRoute = S["com.dongclaw.backend.module.ai.model.response.route.AiSceneRouteResponse"];
type BillingRule = S["com.dongclaw.backend.module.ai.model.response.billing.PointBillingRuleResponse"];

const createOfficialAssistant: ResourceAction = {
  key: "import-official-assistant",
  label: "上传官方 dong虾",
  description: "上传一个或多个 SKILL.md 和头像图片，并选择已发布的运行场景与积分规则。第一份文档提供名称、岗位说明和欢迎语，其余文档作为内置 Skill。",
  recovery: "任一步骤失败都会回滚；成功后生成配置草稿，发布前不影响客户端。",
  tone: "primary",
  fields: [
    {
      key: "skillFiles", label: "内置 Skill", placeholder: "选择 SKILL.md",
      type: "file", required: true, repeatable: true, minFiles: 1, maxFiles: 20,
      accept: ".md,text/markdown,text/plain",
      help: "至少保留一个。点击“添加一个 Skill”继续增加，每一项都可以单独删除。",
    },
    { key: "avatar", label: "头像图片", placeholder: "选择图片", type: "file", required: true, accept: "image/png,image/jpeg" },
    {
      key: "sceneCode", label: "运行场景", placeholder: "选择已发布场景", type: "select", required: true,
      async loadOptions() {
        const result = await api.GET("/api/admin/v1/scene-routes", { params: { query: { pageNo: 1, pageSize: 100, sortBy: "updatedAt", sortDirection: "DESC" } } });
        return (dataOf(result, "运行场景加载失败。").items ?? [])
          .filter((item: SceneRoute) => item.status === "ACTIVE")
          .map((item: SceneRoute) => ({
            label: item.primaryModelName ? `${item.primaryModelName} · ${item.requiredCapability ?? "通用能力"}` : "未命名运行场景",
            value: item.sceneCode ?? "",
            description: `超时 ${item.taskTimeoutSeconds ?? 0} 秒`,
          }));
      },
    },
    {
      key: "billingRuleKey", label: "积分规则", placeholder: "选择已发布规则", type: "select", required: true,
      async loadOptions() {
        const result = await api.GET("/api/admin/v1/point-billing-rules", { params: { query: { pageNo: 1, pageSize: 100, sortBy: "updatedAt", sortDirection: "DESC" } } });
        return (dataOf(result, "积分规则加载失败。").items ?? [])
          .filter((item: BillingRule) => item.status === "ACTIVE")
          .map((item: BillingRule) => ({
            label: item.displayName ?? "未命名积分规则",
            value: item.ruleKey ?? "",
            description: `基础 ${item.basePoints ?? "0"} · 预留 ${item.reservedPoints ?? "0"} · 最高 ${item.maximumSettledPoints ?? "0"} 积分`,
          }));
      },
    },
    { key: "sortOrder", label: "展示顺序", placeholder: "例如 10", type: "number", required: true },
  ],
  async execute(values, _row, files) {
    const skillFiles = [...(files?.entries() ?? [])]
      .filter(([key]) => key.startsWith("skillFiles::"))
      .sort(([left], [right]) => Number(left.split("::")[1]) - Number(right.split("::")[1]))
      .map(([, file]) => file);
    const avatar = files?.get("avatar");
    if (!skillFiles.length || skillFiles.some((file) => file.name.toLowerCase() !== "skill.md")) {
      throw new Error("每一项都必须选择文件名为 SKILL.md 的文档。");
    }
    if (!avatar) throw new Error("请选择头像图片。");
    const sceneCode = required(values, "sceneCode", "运行场景");
    const billingRuleKey = required(values, "billingRuleKey", "积分规则");
    const sortOrder = required(values, "sortOrder", "展示顺序");
    const form = new FormData();
    form.append("sceneCode", sceneCode);
    form.append("billingRuleKey", billingRuleKey);
    form.append("sortOrder", sortOrder);
    skillFiles.forEach((file) => form.append("skillFiles", file, file.name));
    form.append("avatar", avatar, avatar.name);
    ensureAction(
      await api.POST("/api/admin/v1/official-assistants/import", {
        body: { sceneCode, billingRuleKey, sortOrder, skillFiles: skillFiles.map((file) => file.name), avatar: avatar.name },
        bodySerializer: () => form,
      }),
      "官方 dong虾配置上传失败。",
    );
  },
};

const publishOfficialAssistant: ResourceAction = {
  key: "publish-official-assistant",
  label: "发布配置",
  description: "发布该官方 dong虾配置，客户端清单仍需单独发布。",
  recovery: "可以创建新配置版本并再次发布；历史配置保留。",
  tone: "danger",
  fields: [],
  visible: (row) => row.status === "DRAFT",
  confirmationText: (row) => row?.id,
  async execute(_values, row) {
    const assistantId = requireRow(row).id;
    ensureAction(await api.POST("/api/admin/v1/official-assistants/{assistantId}/publish", { params: { path: { assistantId } } }), "官方 dong虾配置发布失败。");
  },
};

const publishManifest: ResourceAction = {
  key: "publish-manifest",
  label: "发布客户端清单",
  description: "把当前已发布的十只官方 dong虾配置生成并发布为客户端清单。",
  recovery: "发现问题后可回滚到上一版清单。",
  tone: "danger",
  fields: [],
  confirmationText: () => "发布清单",
  async execute(values) {
    ensureAction(
      await api.POST("/api/admin/v1/official-assistants/manifest/publish", { params: { header: { "Idempotency-Key": idempotencyKey(values) } } }),
      "官方 dong虾客户端清单发布失败。",
    );
  },
};

const rollbackManifest: ResourceAction = {
  key: "rollback-manifest",
  label: "回滚上一版清单",
  description: "将客户端清单回滚到上一版已发布版本。",
  recovery: "原清单和回滚记录都会保留，可修复配置后重新发布。",
  tone: "danger",
  fields: [],
  confirmationText: () => "回滚清单",
  async execute(values) {
    ensureAction(
      await api.POST("/api/admin/v1/official-assistants/manifest/rollback", { params: { header: { "Idempotency-Key": idempotencyKey(values) } } }),
      "官方 dong虾客户端清单回滚失败。",
    );
  },
};

const importSkill: ResourceAction = {
  key: "import-skill",
  label: "上传 Skill",
  description: "上传 SKILL.md 和图标图片。系统解析文档、生成技术标识、封装签名版本并发布到 Skill 大厅。",
  recovery: "任一步骤失败都会回滚，不会留下不完整的 Skill 或图标资源。",
  tone: "primary",
  fields: [
    {
      key: "categoryId",
      label: "所属分类",
      placeholder: "选择大厅分类",
      type: "select",
      required: true,
      async loadOptions() {
        const result = await api.GET("/api/admin/v1/skill-categories");
        return dataOf(result, "Skill 分类加载失败。")
          .filter((category: SkillCategory) => category.status === "ACTIVE")
          .map((category: SkillCategory) => ({
            label: category.label ?? "未命名分类",
            value: category.categoryId ?? "",
            description: `${category.skillCount ?? 0} 个 Skill`,
          }));
      },
    },
    { key: "skillFile", label: "Skill 文档", placeholder: "选择 SKILL.md", type: "file", required: true, accept: ".md,text/markdown,text/plain" },
    { key: "icon", label: "Skill 图标", placeholder: "选择图片", type: "file", required: true, accept: "image/png,image/jpeg" },
  ],
  async execute(values, _row, files) {
    const skillFile = files?.get("skillFile");
    const icon = files?.get("icon");
    if (!skillFile || skillFile.name.toLowerCase() !== "skill.md") throw new Error("请选择文件名为 SKILL.md 的文档。");
    if (!icon) throw new Error("请选择 Skill 图标图片。");
    const categoryId = required(values, "categoryId", "所属分类");
    const form = new FormData();
    form.append("categoryId", categoryId);
    form.append("skillFile", skillFile, skillFile.name);
    form.append("icon", icon, icon.name);
    ensureAction(
      await api.POST("/api/admin/v1/skills/import", {
        body: { categoryId, skillFile: skillFile.name, icon: icon.name },
        bodySerializer: () => form,
      }),
      "Skill 上传失败。",
    );
  },
};

const createCategory: ResourceAction = {
  key: "create-category",
  label: "创建分类",
  description: "创建供 Skill 大厅使用的分类与排序。",
  recovery: "分类创建后可由后端状态管理；不会改变已有 Skill 的签名版本。",
  tone: "primary",
  fields: [
    { key: "label", label: "分类名称", placeholder: "中文展示名称", required: true },
    { key: "sortOrder", label: "排序", placeholder: "例如 10", type: "number" },
  ],
  async execute(values) {
    const body = {
      label: required(values, "label", "分类名称"),
      sortOrder: optionalNumber(values, "sortOrder"),
    } satisfies CategoryCreate;
    ensureAction(await api.POST("/api/admin/v1/skill-categories", { body }), "Skill 分类创建失败。");
  },
};

export const productCoreActionMap: PageActionMap = {
  "official-assistants": {
    assistants: { actions: [createOfficialAssistant, publishManifest, rollbackManifest], rowActions: [publishOfficialAssistant] },
    manifest: { actions: [publishManifest, rollbackManifest] },
  },
  skills: { skills: { actions: [importSkill] }, categories: { actions: [createCategory] } },
};
