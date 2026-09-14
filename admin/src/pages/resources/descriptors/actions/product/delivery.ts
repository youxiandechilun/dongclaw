import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../display";
import { booleanValue, csv, dateTime, ensureAction, numberValue, optional, optionalNumber, required, requireRow } from "../core/shared";
import type { PageActionMap } from "../core/types";

type S = components["schemas"];
type ReleaseCreate = S["com.dongclaw.backend.module.release.model.ClientReleaseRequests.Create"];
type ReleaseComponent = S["com.dongclaw.backend.module.release.model.ClientReleaseRequests.Component"];
type LegalCreate = S["com.dongclaw.backend.module.content.model.ContentRequests.CreateLegal"];
type AnnouncementCreate = S["com.dongclaw.backend.module.content.model.ContentRequests.CreateAnnouncement"];

function releaseComponents(values: ReadonlyMap<string, string>): ReleaseComponent[] {
  const lines = (values.get("components") ?? "")
    .split(/\n/)
    .map((line) => line.trim())
    .filter(Boolean);
  return lines.map((line) => {
    const [name, version, ...rest] = line.split("=").map((part) => part.trim());
    if (!name || !version || rest.length) throw new Error("组件必须每行使用“名称=版本”格式。");
    return { name, version };
  });
}

const createRelease: ResourceAction = {
  key: "create-release",
  label: "创建客户端版本",
  description: "登记真实 Windows 更新包、摘要、签名、组件版本和发布说明。",
  recovery: "新版本先保持草稿；验证失败可修正包信息后重新创建，已发布版本可以暂停。",
  tone: "primary",
  fields: [
    { key: "version", label: "版本号", placeholder: "例如 1.2.0", required: true },
    {
      key: "channel",
      label: "发布渠道",
      placeholder: "选择渠道",
      type: "select",
      required: true,
      options: [
        { label: "稳定版", value: "STABLE" },
        { label: "测试版", value: "BETA" },
      ],
    },
    { key: "minimumVersion", label: "最低可升级版本", placeholder: "例如 1.0.0", required: true },
    { key: "releaseNotes", label: "发布说明", placeholder: "每行一项", type: "textarea", required: true },
    { key: "packageUrl", label: "更新包地址", placeholder: "真实 HTTPS 资源地址", required: true },
    { key: "packageSize", label: "包大小（字节）", placeholder: "例如 104857600", type: "number" },
    { key: "packageSha256", label: "包 SHA-256", placeholder: "64 位十六进制摘要", required: true },
    { key: "signatureAlgorithm", label: "签名算法", placeholder: "例如 Ed25519", required: true },
    { key: "signingPublicKey", label: "签名公钥", placeholder: "用于客户端验签的公钥", type: "textarea", required: true },
    { key: "signature", label: "更新包签名", placeholder: "真实签名值", type: "password", required: true },
    { key: "forcedUpdate", label: "强制更新", placeholder: "", type: "switch" },
    { key: "officialSkillVersion", label: "官方 Skill 版本", placeholder: "与安装包一致的版本", required: true },
    { key: "skillPackageFormatVersion", label: "Skill 包格式版本", placeholder: "例如 1", required: true },
    { key: "components", label: "组件版本", placeholder: "每行填写 名称=版本", type: "textarea", required: true },
  ],
  async execute(values) {
    const channel = required(values, "channel", "发布渠道");
    if (channel !== "STABLE" && channel !== "BETA") throw new Error("发布渠道无效。");
    const body = {
      version: required(values, "version", "版本号"),
      channel,
      minimumVersion: required(values, "minimumVersion", "最低可升级版本"),
      releaseNotes: csv(values, "releaseNotes"),
      packageUrl: required(values, "packageUrl", "更新包地址"),
      packageSize: optionalNumber(values, "packageSize"),
      packageSha256: required(values, "packageSha256", "包 SHA-256"),
      signatureAlgorithm: required(values, "signatureAlgorithm", "签名算法"),
      signingPublicKey: required(values, "signingPublicKey", "签名公钥"),
      signature: required(values, "signature", "更新包签名"),
      forcedUpdate: booleanValue(values, "forcedUpdate"),
      officialSkillVersion: required(values, "officialSkillVersion", "官方 Skill 版本"),
      skillPackageFormatVersion: required(values, "skillPackageFormatVersion", "Skill 包格式版本"),
      components: releaseComponents(values),
    } satisfies ReleaseCreate;
    ensureAction(await api.POST("/api/admin/v1/client-releases", { body }), "客户端版本创建失败。");
  },
};

const createLegal: ResourceAction = {
  key: "create-legal",
  label: "创建协议草稿",
  description: "创建用户协议、隐私政策或充值退款规则的新草稿版本。",
  recovery: "草稿不会影响现有用户；发布后历史版本仍保留。",
  tone: "primary",
  fields: [
    {
      key: "type",
      label: "协议类型",
      placeholder: "选择类型",
      type: "select",
      required: true,
      options: [
        { label: "用户协议", value: "USER_AGREEMENT" },
        { label: "隐私政策", value: "PRIVACY_POLICY" },
        { label: "充值退款规则", value: "RECHARGE_REFUND_RULE" },
      ],
    },
    { key: "version", label: "文档版本", placeholder: "例如 2026.08", required: true },
    { key: "title", label: "标题", placeholder: "客户端显示标题", required: true },
    { key: "summary", label: "摘要", placeholder: "本次版本说明", type: "textarea", required: true },
    { key: "bodyHtml", label: "协议 HTML 正文", placeholder: "经过审核的完整 HTML 正文", type: "textarea", required: true },
    { key: "requiresReconfirmation", label: "要求重新确认", placeholder: "", type: "switch" },
    { key: "minimumClientVersion", label: "最低客户端版本", placeholder: "可选" },
    {
      key: "audience",
      label: "适用人群",
      placeholder: "选择人群",
      type: "select",
      required: true,
      options: [
        { label: "全部用户", value: "ALL_USERS" },
        { label: "新用户", value: "NEW_USERS" },
        { label: "已有用户", value: "EXISTING_USERS" },
      ],
    },
    { key: "effectiveAt", label: "生效日期", placeholder: "选择日期", type: "date", required: true },
  ],
  async execute(values) {
    const type = required(values, "type", "协议类型");
    const audience = required(values, "audience", "适用人群");
    if (!["USER_AGREEMENT", "PRIVACY_POLICY", "RECHARGE_REFUND_RULE"].includes(type)) throw new Error("协议类型无效。");
    if (!["ALL_USERS", "NEW_USERS", "EXISTING_USERS"].includes(audience)) throw new Error("适用人群无效。");
    const effectiveAt = dateTime(values, "effectiveAt");
    if (!effectiveAt) throw new Error("请选择生效日期。");
    const body = {
      documentKey: type,
      type: type as LegalCreate["type"],
      version: required(values, "version", "文档版本"),
      title: required(values, "title", "标题"),
      summary: required(values, "summary", "摘要"),
      bodyHtml: required(values, "bodyHtml", "协议正文"),
      requiresReconfirmation: booleanValue(values, "requiresReconfirmation"),
      minimumClientVersion: optional(values, "minimumClientVersion"),
      audience: audience as LegalCreate["audience"],
      effectiveAt,
    } satisfies LegalCreate;
    ensureAction(await api.POST("/api/admin/v1/legal-documents", { body }), "协议草稿创建失败。");
  },
};

const createAnnouncement: ResourceAction = {
  key: "create-announcement",
  label: "创建公告草稿",
  description: "创建客户端公告或维护通知草稿，发布前不会触达用户。",
  recovery: "草稿可继续调整；发布后可以停止展示，历史触达记录保留。",
  tone: "primary",
  fields: [
    {
      key: "type",
      label: "公告类型",
      placeholder: "选择类型",
      type: "select",
      required: true,
      options: [
        { label: "一般公告", value: "GENERAL" },
        { label: "维护通知", value: "MAINTENANCE" },
      ],
    },
    { key: "title", label: "标题", placeholder: "客户端公告标题", required: true },
    { key: "body", label: "正文", placeholder: "完整公告内容", type: "textarea", required: true },
    {
      key: "audience",
      label: "触达人群",
      placeholder: "选择人群",
      type: "select",
      required: true,
      options: [
        { label: "全部用户", value: "ALL_USERS" },
        { label: "新用户", value: "NEW_USERS" },
        { label: "已有用户", value: "EXISTING_USERS" },
      ],
    },
    { key: "requiresAcknowledgement", label: "要求用户确认", placeholder: "", type: "switch" },
    { key: "minimumClientVersion", label: "最低客户端版本", placeholder: "可选" },
    { key: "displayStartsAt", label: "开始展示日期", placeholder: "选择日期", type: "date", required: true },
    { key: "displayEndsAt", label: "停止展示日期", placeholder: "可选", type: "date" },
  ],
  async execute(values) {
    const type = required(values, "type", "公告类型");
    const audience = required(values, "audience", "触达人群");
    if (type !== "GENERAL" && type !== "MAINTENANCE") throw new Error("公告类型无效。");
    if (!["ALL_USERS", "NEW_USERS", "EXISTING_USERS"].includes(audience)) throw new Error("触达人群无效。");
    const displayStartsAt = dateTime(values, "displayStartsAt");
    if (!displayStartsAt) throw new Error("请选择开始展示日期。");
    const body = {
      type,
      title: required(values, "title", "标题"),
      body: required(values, "body", "正文"),
      audience: audience as AnnouncementCreate["audience"],
      requiresAcknowledgement: booleanValue(values, "requiresAcknowledgement"),
      minimumClientVersion: optional(values, "minimumClientVersion"),
      displayStartsAt,
      displayEndsAt: dateTime(values, "displayEndsAt"),
    } satisfies AnnouncementCreate;
    ensureAction(await api.POST("/api/admin/v1/announcements", { body }), "公告草稿创建失败。");
  },
};

function lifecycle(key: string, label: string, kind: "legal" | "announcement", endpoint: "publish" | "stop", statuses: readonly string[]): ResourceAction {
  return {
    key,
    label,
    description: endpoint === "publish" ? "发布后将按人群和时间配置真实生效。" : "停止客户端继续展示该公告。",
    recovery: endpoint === "publish" ? "历史版本保留；需要调整时创建新草稿版本。" : "停止记录保留，需要再次触达时创建新公告。",
    tone: "danger",
    fields: [],
    visible: (row) => statuses.includes(row.status ?? ""),
    confirmationText: (row) => row?.id,
    async execute(_values, row) {
      const id = requireRow(row).id;
      if (kind === "legal") {
        ensureAction(await api.POST("/api/admin/v1/legal-documents/{documentId}/publish", { params: { path: { documentId: id } } }), `${label}失败。`);
      } else if (endpoint === "publish") {
        ensureAction(await api.POST("/api/admin/v1/announcements/{announcementId}/publish", { params: { path: { announcementId: id } } }), `${label}失败。`);
      } else {
        ensureAction(await api.POST("/api/admin/v1/announcements/{announcementId}/stop", { params: { path: { announcementId: id } } }), `${label}失败。`);
      }
    },
  };
}

export const deliveryActionMap: PageActionMap = {
  releases: { releases: { actions: [createRelease] } },
  content: {
    legal: { actions: [createLegal], rowActions: [lifecycle("publish-legal", "发布协议", "legal", "publish", ["DRAFT", "READY_TO_PUBLISH"])] },
    announcements: {
      actions: [createAnnouncement],
      rowActions: [
        lifecycle("publish-announcement", "发布公告", "announcement", "publish", ["DRAFT"]),
        lifecycle("stop-announcement", "停止公告", "announcement", "stop", ["PUBLISHED"]),
      ],
    },
  },
};
