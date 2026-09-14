import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../display";
import { booleanValue, ensureAction, optional, optionalNumber, required, requireRow } from "../core/shared";
import { credentialOptions } from "../core/options";
import { uploadManagedImage } from "../core/images";
import type { PageActionMap } from "../core/types";

type S = components["schemas"];
type ChannelSave = S["com.dongclaw.backend.module.channel.model.request.AdminChannelRequests.Save"];
type Permission = S["com.dongclaw.backend.module.channel.model.request.AdminChannelRequests.Permission"];
type TestMessage = S["com.dongclaw.backend.module.channel.model.request.AdminChannelRequests.TestMessage"];
type RevokeBinding = S["com.dongclaw.backend.module.channel.model.request.AdminChannelRequests.RevokeBinding"];

function permissions(values: ReadonlyMap<string, string>): Permission[] {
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

const createChannel: ResourceAction = {
  key: "create-channel",
  label: "创建渠道草稿",
  description: "创建 dongclaw 官方手机聊天渠道配置；管理员端不创建用户绑定二维码。",
  recovery: "未发布配置不接收用户任务；凭据只保留不可回读引用，可停用阻止新绑定与新任务。",
  tone: "primary",
  fields: [
    {
      key: "platformKey",
      label: "平台",
      placeholder: "选择官方平台",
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
    { key: "name", label: "渠道名称", placeholder: "运营可识别名称", required: true },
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
    { key: "icon", label: "渠道图标", placeholder: "选择图片（可选）", type: "file", accept: "image/png,image/jpeg" },
    { key: "externalIdentifier", label: "平台应用标识", placeholder: "真实 AppId、CorpId 或机器人标识", required: true },
    { key: "credentialId", label: "安全凭据", placeholder: "选择聊天渠道凭据", type: "select", required: true, loadOptions: () => credentialOptions(["CHAT_CHANNEL_SECRET"]) },
    { key: "gatewayBaseUrl", label: "网关基础地址", placeholder: "真实 HTTPS 网关地址", required: true },
    { key: "callbackPath", label: "回调路径", placeholder: "例如 /callbacks/feishu", required: true },
    { key: "allowPrivateChat", label: "允许私聊", placeholder: "", type: "switch" },
    { key: "allowGroupChat", label: "允许群聊", placeholder: "", type: "switch" },
    { key: "rateLimitPerMinute", label: "每分钟限流", placeholder: "例如 30", type: "number" },
    { key: "permissions", label: "消息权限", placeholder: "每行填写 权限键=显示名称", type: "textarea", required: true },
  ],
  async execute(values, _row, files) {
    const platformKey = required(values, "platformKey", "平台");
    const environment = required(values, "environment", "环境");
    const platforms = ["FEISHU", "DINGTALK", "QQ", "WECHAT_OFFICIAL", "WECOM"] as const;
    if (!platforms.includes(platformKey as (typeof platforms)[number])) throw new Error("平台无效。");
    if (environment !== "PRODUCTION" && environment !== "SANDBOX") throw new Error("环境无效。");
    const body = {
      platformKey: platformKey as ChannelSave["platformKey"],
      name: required(values, "name", "渠道名称"),
      environment,
      iconUrl: files?.get("icon") ? await uploadManagedImage(files.get("icon")!, `${required(values, "name", "渠道名称")}图标`) : undefined,
      externalIdentifier: required(values, "externalIdentifier", "平台应用标识"),
      credentialId: required(values, "credentialId", "安全凭据"),
      gatewayBaseUrl: required(values, "gatewayBaseUrl", "网关基础地址"),
      callbackPath: required(values, "callbackPath", "回调路径"),
      allowPrivateChat: booleanValue(values, "allowPrivateChat"),
      allowGroupChat: booleanValue(values, "allowGroupChat"),
      rateLimitPerMinute: optionalNumber(values, "rateLimitPerMinute"),
      permissions: permissions(values),
    } satisfies ChannelSave;
    ensureAction(await api.POST("/api/admin/v1/chat-channels", { body }), "手机聊天渠道草稿创建失败。");
  },
};

function lifecycle(endpoint: "validate" | "publish" | "disable", label: string, statuses: readonly string[], tone: ResourceAction["tone"]): ResourceAction {
  return {
    key: `channel-${endpoint}`,
    label,
    description:
      endpoint === "validate"
        ? "真实校验平台鉴权、回调、收消息和发消息能力。"
        : endpoint === "publish"
          ? "发布后客户端可以展示该官方渠道并由用户自主绑定。"
          : "停止新绑定和新任务，不在管理员端伪造解绑。",
    recovery: endpoint === "disable" ? "修复配置并重新校验发布后恢复。" : "配置和校验记录保留，可停用阻止继续使用。",
    tone,
    fields: [],
    visible: (row) => statuses.includes(row.status ?? ""),
    confirmationText: tone === "danger" ? (row) => row?.id : undefined,
    async execute(_values, row) {
      const configurationId = requireRow(row).id;
      const result =
        endpoint === "validate"
          ? await api.POST("/api/admin/v1/chat-channels/{configurationId}/validate", { params: { path: { configurationId } } })
          : endpoint === "publish"
            ? await api.POST("/api/admin/v1/chat-channels/{configurationId}/publish", { params: { path: { configurationId } } })
            : await api.POST("/api/admin/v1/chat-channels/{configurationId}/disable", { params: { path: { configurationId } } });
      ensureAction(result, `${label}失败。`);
    },
  };
}

const testMessage: ResourceAction = {
  key: "channel-test-message",
  label: "发送真实测试消息",
  description: "向已经登记的测试会话发送真实平台消息，可能产生平台费用。",
  recovery: "发送结果和供应商消息编号会保留；失败不会伪装为成功。",
  tone: "warning",
  fields: [
    { key: "registeredConversationId", label: "测试会话", placeholder: "填写平台已登记的目标会话", required: true },
    { key: "content", label: "测试内容", placeholder: "明确标注为测试消息的内容", type: "textarea", required: true },
  ],
  visible: (row) => row.status === "ACTIVE",
  confirmationText: (row) => row?.id,
  async execute(values, row) {
    const configurationId = requireRow(row).id;
    const body = { registeredConversationId: required(values, "registeredConversationId", "测试会话"), content: required(values, "content", "测试内容") } satisfies TestMessage;
    ensureAction(await api.POST("/api/admin/v1/chat-channels/{configurationId}/test-messages", { params: { path: { configurationId } }, body }), "真实测试消息发送失败。");
  },
};

const revokeBinding: ResourceAction = {
  key: "revoke-binding",
  label: "撤销用户绑定",
  description: "因安全原因撤销现有绑定；不能由管理员手工创建替代绑定。",
  recovery: "用户需要在 Windows 客户端重新生成一次性二维码并自主确认绑定。",
  tone: "danger",
  fields: [{ key: "reason", label: "撤销原因", placeholder: "填写真实安全或用户请求依据", type: "textarea", required: true }],
  visible: (row) => !["REVOKED", "DISABLED"].includes(row.status ?? ""),
  confirmationText: (row) => row?.id,
  async execute(values, row) {
    const bindingId = requireRow(row).id;
    const body = { reason: required(values, "reason", "撤销原因") } satisfies RevokeBinding;
    ensureAction(await api.POST("/api/admin/v1/chat-bindings/{bindingId}/revoke", { params: { path: { bindingId } }, body }), "用户渠道绑定撤销失败。");
  },
};

export const channelActionMap: PageActionMap = {
  channels: {
    channels: {
      actions: [createChannel],
      rowActions: [
        lifecycle("validate", "真实校验", ["DRAFT", "ERROR"], "primary"),
        lifecycle("publish", "发布渠道", ["READY_TO_PUBLISH"], "danger"),
        testMessage,
        lifecycle("disable", "停用渠道", ["ACTIVE"], "danger"),
      ],
    },
    bindings: { rowActions: [revokeBinding] },
  },
};
