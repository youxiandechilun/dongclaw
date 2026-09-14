import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../display";
import { ensureAction, optionalNumber, required, requireRow } from "../core/shared";
import { billingRuleOptions, routeOptions } from "../core/options";

type OfficialUpdate = components["schemas"]["com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantUpdateRequest"];

export const editOfficial: ResourceAction = {
  key: "edit-official",
  label: "编辑配置草稿",
  description: "读取官方 dong虾当前配置，修改岗位文案、场景和排序；可同时上传多份 SKILL.md 替换内置 Skill。",
  recovery: "编辑已发布配置会创建新草稿并复制原有 Skill；不上传新文档时保留原有 Skill，上传后整组替换且至少保留一个。",
  tone: "primary",
  fields: [
    { key: "name", label: "显示名称", placeholder: "官方名称", required: true },
    { key: "roleSummary", label: "岗位说明", placeholder: "面向用户的说明", type: "textarea", required: true },
    { key: "roleInstruction", label: "角色指令", placeholder: "完整指令", type: "textarea", required: true },
    { key: "greeting", label: "欢迎语", placeholder: "完整欢迎语", type: "textarea", required: true },
    { key: "sceneCode", label: "运行场景", placeholder: "选择已发布场景", type: "select", required: true, loadOptions: () => routeOptions("code") },
    { key: "billingRuleKey", label: "积分规则", placeholder: "选择已发布规则", type: "select", required: true, loadOptions: () => billingRuleOptions("key") },
    { key: "existingSkills", label: "当前内置 Skill", placeholder: "当前没有内置 Skill", type: "textarea", readonly: true },
    {
      key: "skillFiles", label: "替换内置 Skill（可选）", placeholder: "选择 SKILL.md",
      type: "file", repeatable: true, minFiles: 1, maxFiles: 20,
      accept: ".md,text/markdown,text/plain",
      help: "不选择文件会保留上方列表；选择后将按当前顺序替换全部内置 Skill。点击加号可继续添加，每项可以单独删除。",
    },
    { key: "sortOrder", label: "排序", placeholder: "可选", type: "number" },
    { key: "version", label: "资源版本", placeholder: "自动读取", required: true },
  ],
  async initialValues(row) {
    const assistantId = requireRow(row).id;
    const item = ensureAction(await api.GET("/api/admin/v1/official-assistants/{assistantId}", { params: { path: { assistantId } } }), "官方 dong虾详情加载失败。");
    return new Map([
      ["name", item.name ?? ""],
      ["roleSummary", item.roleSummary ?? ""],
      ["roleInstruction", item.roleInstruction ?? ""],
      ["greeting", item.greeting ?? ""],
      ["sceneCode", item.sceneCode ?? ""],
      ["billingRuleKey", item.billingRuleKey ?? ""],
      ["existingSkills", (item.builtInSkills ?? []).map((skill, index) => `${index + 1}. ${skill.name ?? "未命名 Skill"}`).join("\n")],
      ["avatarUrl", item.avatarUrl ?? ""],
      ["avatarResourceVersion", item.avatarResourceVersion ?? ""],
      ["sortOrder", String(item.sortOrder ?? "")],
      ["version", item.version ?? ""],
    ]);
  },
  async execute(values, row, files) {
    const assistantId = requireRow(row).id;
    const body = {
      name: required(values, "name", "显示名称"),
      roleSummary: required(values, "roleSummary", "岗位说明"),
      roleInstruction: required(values, "roleInstruction", "角色指令"),
      greeting: required(values, "greeting", "欢迎语"),
      sceneCode: required(values, "sceneCode", "运行场景"),
      billingRuleKey: required(values, "billingRuleKey", "积分规则"),
      avatarUrl: required(values, "avatarUrl", "当前头像资源"),
      avatarResourceVersion: optionalNumber(values, "avatarResourceVersion"),
      sortOrder: optionalNumber(values, "sortOrder"),
      version: optionalNumber(values, "version"),
    } satisfies OfficialUpdate;
    const updated = ensureAction(await api.PATCH("/api/admin/v1/official-assistants/{assistantId}", { params: { path: { assistantId } }, body }), "官方 dong虾草稿更新失败。");
    const skillFiles = [...(files?.entries() ?? [])]
      .filter(([key]) => key.startsWith("skillFiles::"))
      .sort(([left], [right]) => Number(left.split("::")[1]) - Number(right.split("::")[1]))
      .map(([, file]) => file);
    if (!skillFiles.length) return;
    if (skillFiles.some((file) => file.name.toLowerCase() !== "skill.md")) {
      throw new Error("每一个内置 Skill 都必须选择文件名为 SKILL.md 的文档。");
    }
    const form = new FormData();
    skillFiles.forEach((file) => form.append("skillFiles", file, file.name));
    ensureAction(await api.POST("/api/admin/v1/official-assistants/{assistantId}/skills", {
      params: { path: { assistantId }, query: { version: Number(updated.version ?? 0) } },
      body: { skillFiles: skillFiles.map((file) => file.name) },
      bodySerializer: () => form,
    }), "官方 dong虾内置 Skill 替换失败。");
  },
};
