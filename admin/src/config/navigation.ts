export type PageKey =
  | "dashboard"
  | "exceptions"
  | "users"
  | "orders"
  | "points"
  | "packages"
  | "payments"
  | "invoices"
  | "requests"
  | "tasks"
  | "usage"
  | "point-audit"
  | "monitoring"
  | "official-assistants"
  | "avatars"
  | "skills"
  | "ai-services"
  | "channels"
  | "releases"
  | "content"
  | "account-login"
  | "messages"
  | "security"
  | "system-status"
  | "operation-logs"
  | "settings";

export interface NavigationItem {
  readonly key: PageKey;
  readonly label: string;
  readonly path: string;
  readonly icon: NavigationIconKey;
  readonly capability?: string;
}

export type NavigationIconKey =
  | "dashboard" | "warning" | "user" | "order" | "points" | "gift" | "payment" | "invoice" | "request"
  | "task" | "usage" | "audit" | "monitor" | "assistant" | "avatar" | "custom" | "skill" | "aiService"
  | "channel" | "release" | "content" | "login" | "message" | "security" | "status" | "log" | "setting";

export interface NavigationGroup {
  readonly key: string;
  readonly label: string;
  readonly icon: "data" | "billing" | "ai" | "product" | "system";
  readonly items: readonly NavigationItem[];
}

export const navigation: readonly NavigationGroup[] = [
  {
    key: "data",
    label: "数据中心",
    icon: "data",
    items: [
      { key: "dashboard", label: "经营仪表盘", path: "/dashboard", icon: "dashboard" },
      { key: "exceptions", label: "异常中心", path: "/exceptions", icon: "warning" },
    ],
  },
  {
    key: "billing",
    label: "用户与账务",
    icon: "billing",
    items: [
      { key: "users", label: "用户列表", path: "/users", icon: "user" },
      { key: "orders", label: "充值订单", path: "/billing/orders", icon: "order" },
      { key: "points", label: "积分流水", path: "/billing/points", icon: "points" },
      { key: "packages", label: "套餐与赠送", path: "/billing/packages", icon: "gift" },
      { key: "payments", label: "支付渠道", path: "/billing/payments", icon: "payment" },
      { key: "invoices", label: "发票管理", path: "/billing/invoices", icon: "invoice" },
      { key: "requests", label: "用户请求", path: "/billing/requests", icon: "request" },
    ],
  },
  {
    key: "ai",
    label: "AI 运营",
    icon: "ai",
    items: [
      { key: "tasks", label: "任务记录", path: "/ai/tasks", icon: "task" },
      { key: "usage", label: "用量与成本", path: "/ai/usage", icon: "usage" },
      {
        key: "point-audit",
        label: "积分成本核对",
        path: "/ai/point-audit",
        icon: "audit",
        capability: "POINT_COST_RECONCILIATION",
      },
      { key: "monitoring", label: "AI 服务监控", path: "/ai/monitoring", icon: "monitor" },
    ],
  },
  {
    key: "product",
    label: "产品配置",
    icon: "product",
    items: [
      {
        key: "official-assistants",
        label: "官方 dong虾",
        path: "/product/official-assistants",
        icon: "assistant",
      },
      { key: "avatars", label: "用户头像库", path: "/product/avatars", icon: "avatar" },
      { key: "skills", label: "Skill 大厅管理", path: "/product/skills", icon: "skill" },
      {
        key: "ai-services",
        label: "AI 服务接入",
        path: "/product/ai-services",
        icon: "aiService",
      },
      { key: "channels", label: "手机聊天渠道", path: "/product/channels", icon: "channel" },
      { key: "releases", label: "客户端版本", path: "/product/releases", icon: "release" },
      { key: "content", label: "协议与公告", path: "/product/content", icon: "content" },
    ],
  },
  {
    key: "system",
    label: "系统管理",
    icon: "system",
    items: [
      {
        key: "account-login",
        label: "账号与登录",
        path: "/system/account-login",
        icon: "login",
      },
      { key: "messages", label: "消息与验证码", path: "/system/messages", icon: "message" },
      { key: "security", label: "安全与风控", path: "/system/security", icon: "security" },
      { key: "system-status", label: "系统状态", path: "/system/status", icon: "status" },
      {
        key: "operation-logs",
        label: "操作记录",
        path: "/system/operation-logs",
        icon: "log",
      },
      { key: "settings", label: "基础设置", path: "/system/settings", icon: "setting" },
    ],
  },
] as const;

export function findNavigationItem(key: PageKey): NavigationItem | undefined {
  return navigation.flatMap((group) => group.items).find((item) => item.key === key);
}

export function findNavigationGroup(key: PageKey): NavigationGroup | undefined {
  return navigation.find((group) => group.items.some((item) => item.key === key));
}
