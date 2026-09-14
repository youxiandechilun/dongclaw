import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../display";
import { booleanValue, dateOnly, dateTime, ensureAction, optional, optionalNumber, required, requireRow } from "../core/shared";
import { credentialOptions } from "../core/options";
import { uploadManagedImage } from "../core/images";
import type { PageActionMap } from "../core/types";
import { editOfficial } from "./official-edit";

type S = components["schemas"];
type ChannelSave = S["com.dongclaw.backend.module.channel.model.request.AdminChannelRequests.Save"];
type Permission = S["com.dongclaw.backend.module.channel.model.request.AdminChannelRequests.Permission"];
type LegalUpdate = S["com.dongclaw.backend.module.content.model.ContentRequests.UpdateLegal"];
type AnnouncementUpdate = S["com.dongclaw.backend.module.content.model.ContentRequests.UpdateAnnouncement"];

function permissionLines(values: ReadonlyMap<string, string>): Permission[] {
  return (values.get("permissions") ?? "")
    .split(/\n/)
    .map((line) => line.trim())
    .filter(Boolean)
    .map((line) => {
      const [key, label, ...rest] = line.split("=").map((part) => part.trim());
      if (!key || !label || rest.length) throw new Error("消息权限必须每行使用“权限键=显示名称”格式。");
      return { key, label };
    });
}

const editChannel: ResourceAction = {
  key: "edit-channel",
  label: "编辑渠道草稿",
  description: "读取最新渠道草稿和不可回读凭据引用后修改。",
  recovery: "活动渠道需先按后端能力创建或恢复草稿；失败时保留输入。",
  tone: "primary",
  fields: [
    {
      key: "platformKey",
      label: "平台",
      placeholder: "选择平台",
      type: "select",
      required: true,
      options: [
        { label: "飞书", value: "FEISHU" },
        { label: "钉钉", value: "DINGTALK" },
        { label: "QQ", value: "QQ" },
        { label: "微信公众号/服务号", value: "WECHAT_OFFICIAL" },
        { label: "企业微信", value: "WECOM" },
      ],
    },
    { key: "name", label: "渠道名称", placeholder: "运营名称", required: true },
    {
      key: "environment",
      label: "环境",
      placeholder: "选择环境",
      type: "select",
      required: true,
      options: [
        { label: "生产", value: "PRODUCTION" },
        { label: "沙箱", value: "SANDBOX" },
      ],
    },
    { key: "icon", label: "渠道图标", placeholder: "选择新图标（可选）", type: "file", accept: "image/png,image/jpeg" },
    { key: "externalIdentifier", label: "平台应用标识", placeholder: "真实应用标识", required: true },
    { key: "credentialId", label: "安全凭据", placeholder: "选择聊天渠道凭据", type: "select", required: true, loadOptions: () => credentialOptions(["CHAT_CHANNEL_SECRET"]) },
    { key: "gatewayBaseUrl", label: "网关基础地址", placeholder: "真实 HTTPS 地址", required: true },
    { key: "callbackPath", label: "回调路径", placeholder: "相对路径", required: true },
    { key: "allowPrivateChat", label: "允许私聊", placeholder: "", type: "switch" },
    { key: "allowGroupChat", label: "允许群聊", placeholder: "", type: "switch" },
    { key: "rateLimitPerMinute", label: "每分钟限流", placeholder: "可选", type: "number" },
    { key: "permissions", label: "消息权限", placeholder: "每行 权限键=显示名称", type: "textarea", required: true },
  ],
  visible: (row) => row.status === "DRAFT" || row.status === "ERROR",
  async initialValues(row) {
    const configurationId = requireRow(row).id;
    const item = ensureAction(await api.GET("/api/admin/v1/chat-channels/{configurationId}", { params: { path: { configurationId } } }), "渠道配置详情加载失败。");
    return new Map([
      ["platformKey", item.platform ?? ""],
      ["name", item.name ?? ""],
      ["environment", item.environment ?? ""],
      ["iconUrl", item.iconUrl ?? ""],
      ["externalIdentifier", item.externalIdentifier ?? ""],
      ["credentialId", item.credentialId ?? ""],
      ["gatewayBaseUrl", item.gatewayBaseUrl ?? ""],
      ["callbackPath", item.callbackUrl ? new URL(item.callbackUrl, window.location.origin).pathname : ""],
      ["allowPrivateChat", String(item.allowPrivateChat ?? false)],
      ["allowGroupChat", String(item.allowGroupChat ?? false)],
      ["rateLimitPerMinute", String(item.rateLimitPerMinute ?? "")],
      ["permissions", (item.messagePermissions ?? []).map((value) => `${value}=${value}`).join("\n")],
    ]);
  },
  async execute(values, row, files) {
    const configurationId = requireRow(row).id;
    const iconFile = files?.get("icon");
    const iconUrl = iconFile ? await uploadManagedImage(iconFile, `${required(values, "name", "渠道名称")}图标`) : optional(values, "iconUrl");
    const platformKey = required(values, "platformKey", "平台");
    const environment = required(values, "environment", "环境");
    const body = {
      platformKey: platformKey as ChannelSave["platformKey"],
      name: required(values, "name", "渠道名称"),
      environment: environment as ChannelSave["environment"],
      iconUrl,
      externalIdentifier: required(values, "externalIdentifier", "平台应用标识"),
      credentialId: required(values, "credentialId", "安全凭据"),
      gatewayBaseUrl: required(values, "gatewayBaseUrl", "网关基础地址"),
      callbackPath: required(values, "callbackPath", "回调路径"),
      allowPrivateChat: booleanValue(values, "allowPrivateChat"),
      allowGroupChat: booleanValue(values, "allowGroupChat"),
      rateLimitPerMinute: optionalNumber(values, "rateLimitPerMinute"),
      permissions: permissionLines(values),
    } satisfies ChannelSave;
    ensureAction(await api.PATCH("/api/admin/v1/chat-channels/{configurationId}", { params: { path: { configurationId } }, body }), "渠道配置草稿更新失败。");
  },
};

const editLegal: ResourceAction = {
  key: "edit-legal",
  label: "编辑协议草稿",
  description: "读取最新协议草稿和乐观锁版本后修改正文与生效范围。",
  recovery: "版本冲突不会覆盖其他管理员的新内容；已发布协议通过新版本调整。",
  tone: "primary",
  fields: [
    { key: "title", label: "标题", placeholder: "客户端标题", required: true },
    { key: "summary", label: "摘要", placeholder: "版本摘要", type: "textarea", required: true },
    { key: "bodyHtml", label: "HTML 正文", placeholder: "完整审核正文", type: "textarea", required: true },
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
    { key: "lockVersion", label: "资源版本", placeholder: "自动读取", required: true },
  ],
  visible: (row) => row.status === "DRAFT" || row.status === "READY_TO_PUBLISH",
  async initialValues(row) {
    const documentId = requireRow(row).id;
    const item = ensureAction(await api.GET("/api/admin/v1/legal-documents/{documentId}", { params: { path: { documentId } } }), "协议详情加载失败。");
    return new Map([
      ["title", item.title ?? ""],
      ["summary", item.summary ?? ""],
      ["bodyHtml", item.bodyHtml ?? ""],
      ["requiresReconfirmation", String(item.requiresReconfirmation ?? false)],
      ["minimumClientVersion", item.clientVersion ?? ""],
      ["audience", item.audience ?? ""],
      ["effectiveAt", dateOnly(item.effectiveAt)],
      ["lockVersion", item.lockVersion ?? ""],
    ]);
  },
  async execute(values, row) {
    const documentId = requireRow(row).id;
    const effectiveAt = dateTime(values, "effectiveAt");
    if (!effectiveAt) throw new Error("请选择生效日期。");
    const body = {
      title: required(values, "title", "标题"),
      summary: required(values, "summary", "摘要"),
      bodyHtml: required(values, "bodyHtml", "HTML 正文"),
      requiresReconfirmation: booleanValue(values, "requiresReconfirmation"),
      minimumClientVersion: optional(values, "minimumClientVersion"),
      audience: required(values, "audience", "适用人群") as LegalUpdate["audience"],
      effectiveAt,
      lockVersion: required(values, "lockVersion", "资源版本"),
    } satisfies LegalUpdate;
    ensureAction(await api.PATCH("/api/admin/v1/legal-documents/{documentId}", { params: { path: { documentId } }, body }), "协议草稿更新失败。");
  },
};

const editAnnouncement: ResourceAction = {
  key: "edit-announcement",
  label: "编辑公告草稿",
  description: "读取最新公告草稿和乐观锁版本后修改。",
  recovery: "版本冲突不会覆盖新内容；已发布公告只能停止并创建新公告。",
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
    { key: "title", label: "标题", placeholder: "公告标题", required: true },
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
    { key: "displayStartsAt", label: "开始日期", placeholder: "选择日期", type: "date", required: true },
    { key: "displayEndsAt", label: "结束日期", placeholder: "可选", type: "date" },
    { key: "lockVersion", label: "资源版本", placeholder: "自动读取", required: true },
  ],
  visible: (row) => row.status === "DRAFT",
  async initialValues(row) {
    const announcementId = requireRow(row).id;
    const item = ensureAction(await api.GET("/api/admin/v1/announcements/{announcementId}", { params: { path: { announcementId } } }), "公告详情加载失败。");
    return new Map([
      ["type", item.type ?? ""],
      ["title", item.title ?? ""],
      ["body", item.body ?? ""],
      ["audience", item.audience ?? ""],
      ["requiresAcknowledgement", String(item.requiresAcknowledgement ?? false)],
      ["minimumClientVersion", item.minimumClientVersion ?? ""],
      ["displayStartsAt", dateOnly(item.displayStartsAt)],
      ["displayEndsAt", dateOnly(item.displayEndsAt)],
      ["lockVersion", item.lockVersion ?? ""],
    ]);
  },
  async execute(values, row) {
    const announcementId = requireRow(row).id;
    const displayStartsAt = dateTime(values, "displayStartsAt");
    if (!displayStartsAt) throw new Error("请选择开始展示日期。");
    const body = {
      type: required(values, "type", "公告类型") as AnnouncementUpdate["type"],
      title: required(values, "title", "标题"),
      body: required(values, "body", "正文"),
      audience: required(values, "audience", "触达人群") as AnnouncementUpdate["audience"],
      requiresAcknowledgement: booleanValue(values, "requiresAcknowledgement"),
      minimumClientVersion: optional(values, "minimumClientVersion"),
      displayStartsAt,
      displayEndsAt: dateTime(values, "displayEndsAt"),
      lockVersion: required(values, "lockVersion", "资源版本"),
    } satisfies AnnouncementUpdate;
    ensureAction(await api.PATCH("/api/admin/v1/announcements/{announcementId}", { params: { path: { announcementId } }, body }), "公告草稿更新失败。");
  },
};

export const productEditActionMap: PageActionMap = {
  channels: { channels: { rowActions: [editChannel] } },
  content: { legal: { rowActions: [editLegal] }, announcements: { rowActions: [editAnnouncement] } },
  "official-assistants": { assistants: { rowActions: [editOfficial] } },
};
