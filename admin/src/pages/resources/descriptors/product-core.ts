import { api } from "@/api/core/http";
import { resolveApiResourceUrl } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import { fallback, formatDateTime, formatFen, formatInteger } from "@/utils/format";
import type { ResourceDefinition } from "../display";
import { mapItems, toneOf } from "../display";
import { dataOf, pageOf } from "./helpers";
import { officialManifestView } from "./product/official-views";

type S = components["schemas"];
type Assistant = S["com.dongclaw.backend.module.assistant.model.response.official.OfficialAssistantResponse"];
type Avatar = S["com.dongclaw.backend.module.avatar.model.response.AdminAvatarResponses.Resource"];
type Skill = S["com.dongclaw.backend.module.skill.model.response.AdminSkillResponses.ListItem"];
type Category = S["com.dongclaw.backend.module.skill.model.response.AdminSkillResponses.Category"];

export const productCoreDefinitions: readonly ResourceDefinition[] = [
  {
    key: "official-assistants",
    title: "官方 dong虾",
    description: "维护十只官方 dong虾的岗位文案、头像资源、四类基础模型能力、客户端排序与配置清单版本。",
    notice: "每只 dong虾必须具备文本推理、图片理解、图片生成和视频生成路由；任一能力缺失时后端将拒绝发布。积分规则在“产品配置 → AI 服务配置 → 积分规则”中维护。",
    primaryAction: "上传官方 dong虾",
    views: [
      {
        key: "assistants",
        label: "官方配置",
        columns: ["名称", "岗位说明", "基础模型能力", "积分规则名称", "内置 Skill", "展示顺序", "配置版本", "发布时间"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/official-assistants", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "sortOrder",
                sortDirection: "ASC",
              },
            },
          });
          return pageOf<Assistant>(r, "官方 dong虾加载失败。", (i) => ({
            id: fallback(i.assistantId),
            cells: [
              fallback(i.name),
              fallback(i.roleSummary),
              "文本 · 看图 · 生图 · 生视频",
              i.billingRuleName ?? "尚未创建对应积分规则",
              formatInteger(i.builtInSkillCount),
              formatInteger(i.sortOrder),
              fallback(i.configurationVersion),
              formatDateTime(i.publishedAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
            avatar: i.avatarUrl ? { src: resolveApiResourceUrl(i.avatarUrl)!, alt: `${i.name ?? "官方 dong虾"}头像` } : undefined,
            actionData: new Map([
              ["sortOrder", String(i.sortOrder ?? "")],
              ["version", String(i.version ?? "")],
              ["billingRuleKey", String(i.billingRuleKey ?? "")],
            ]),
          }));
        },
      },
      officialManifestView,
    ],
  },
  {
    key: "avatars",
    title: "用户头像库",
    description: "统一维护用户可选择的头像图片、标签、排序和启用状态。",
    primaryAction: "上传头像",
    views: [
      {
        key: "library",
        label: "头像资源",
        columns: ["标签", "来源", "媒体类型", "文件大小", "尺寸", "排序", "更新时间"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/avatar-library", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "sortOrder",
                sortDirection: "ASC",
              },
            },
          });
          return pageOf<Avatar>(r, "头像库加载失败。", (i) => ({
            id: fallback(i.avatarId),
            cells: [
              fallback(i.label),
              fallback(i.source),
              fallback(i.mediaType),
              `${formatInteger(i.byteSize)} B`,
              `${fallback(i.width)} × ${fallback(i.height)}`,
              formatInteger(i.sortOrder),
              formatDateTime(i.updatedAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
            avatar: i.url ? { src: resolveApiResourceUrl(i.url)!, alt: `${i.label ?? "用户头像"}图片` } : undefined,
            actionData: new Map([
              ["label", String(i.label ?? "")],
              ["sortOrder", String(i.sortOrder ?? "")],
              ["enabled", i.status === "ACTIVE" ? "true" : "false"],
              ["version", String(i.version ?? "")],
            ]),
          }));
        },
      },
    ],
  },
  {
    key: "skills",
    title: "Skill 大厅管理",
    description: "维护 Skill 元数据、签名版本、权限说明、发布状态和使用指标。",
    notice: "已启用的官方与自定义 dong虾都可按用户安装多个 Skill；依赖、冲突、签名和权限校验不通过时不得启用。",
    primaryAction: "上传 Skill",
    views: [
      {
        key: "skills",
        label: "Skill 列表",
        columns: ["名称", "分类", "发布者", "当前版本", "安装用户", "安装次数", "活跃用户", "成功率", "平均成本", "权限等级", "更新时间"],
        keywordPlaceholder: "当前接口暂不支持关键词筛选",
        async load(p) {
          const r = await api.GET("/api/admin/v1/skills", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<Skill>(r, "Skill 列表加载失败。", (i) => ({
            id: fallback(i.skillId),
            cells: [
              fallback(i.name),
              fallback(i.category),
              fallback(i.publisher),
              fallback(i.currentVersion),
              formatInteger(i.installedUsers),
              formatInteger(i.installations),
              formatInteger(i.activeUsers),
              fallback(i.successRate),
              formatFen(i.averageCost),
              fallback(i.permissionLevel),
              formatDateTime(i.updatedAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
            detailPath: `/product/skills/${i.skillId}`,
          }));
        },
      },
      {
        key: "categories",
        label: "分类与标签",
        columns: ["分类名称", "包含 Skill", "排序"],
        async load() {
          const r = await api.GET("/api/admin/v1/skill-categories");
          return mapItems<Category>(dataOf(r, "Skill 分类加载失败。"), (i) => ({
            id: fallback(i.categoryId),
            cells: [fallback(i.label), `${formatInteger(i.skillCount)} 个`, formatInteger(i.sortOrder)],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
    ],
  },
];
