import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import { fallback, formatDateTime, formatInteger } from "@/utils/format";
import type { ResourceDefinition } from "../../display";
import { mapItems, toneOf } from "../../display";
import { dataOf, pageOf } from "../helpers";

type S = components["schemas"];
type AuthConfig = S["com.dongclaw.backend.module.userauth.model.response.UserAuthConfigurationResponse"];
type LoginMethod = S["com.dongclaw.backend.module.userauth.model.response.LoginMethodOptionResponse"];

export const accessDefinitions: readonly ResourceDefinition[] = [
  {
    key: "account-login",
    title: "账号与登录",
    description: "维护普通用户注册与登录方式、默认方式、会话安全和协议确认策略。",
    notice: "用户登录配置与管理员后台登录配置相互独立。生产后台不提供开发登录入口。",
    primaryAction: "创建登录配置草稿",
    views: [
      {
        key: "methods",
        label: "真实可用方式",
        columns: ["登录方式", "显示名称", "是否启用", "是否默认"],
        async load() {
          const r = await api.GET("/api/admin/v1/user-auth/methods");
          const catalog = dataOf(r, "登录方式真实状态加载失败。");
          return mapItems<LoginMethod>(catalog.options ?? [], (item) => ({
            id: fallback(item.method),
            cells: [fallback(item.method), fallback(item.label), item.enabled ? "已启用" : "未启用", item.isDefault ? "默认方式" : "非默认方式"],
            status: item.enabled ? "ENABLED" : "DISABLED",
            statusTone: item.enabled ? "success" : "info",
          }));
        },
      },
      {
        key: "configurations",
        label: "登录配置",
        columns: ["配置编号", "版本", "注册", "登录", "短信", "微信", "默认方式", "允许切换", "访问令牌秒数", "刷新令牌秒数", "最大会话", "最近校验", "发布时间"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/user-auth/configurations", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<AuthConfig>(r, "登录配置加载失败。", (i) => ({
            id: fallback(i.configurationId),
            cells: [
              fallback(i.configurationId),
              fallback(i.configurationVersion),
              i.registrationEnabled ? "启用" : "停用",
              i.loginEnabled ? "启用" : "停用",
              i.smsEnabled ? "启用" : "停用",
              i.wechatEnabled ? "启用" : "停用",
              fallback(i.defaultMethod),
              i.allowMethodSwitch ? "允许" : "禁止",
              formatInteger(i.accessTokenSeconds),
              formatInteger(i.refreshTokenSeconds),
              formatInteger(i.maxActiveSessions),
              formatDateTime(i.lastValidatedAt),
              formatDateTime(i.publishedAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
    ],
  },
];
