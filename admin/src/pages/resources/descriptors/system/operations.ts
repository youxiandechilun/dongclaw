import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import { fallback, formatDateTime, formatInteger } from "@/utils/format";
import type { ResourceDefinition } from "../../display";
import { mapItems, toneOf } from "../../display";
import { dataOf, pageOf } from "../helpers";

type S = components["schemas"];
type SystemStatus = S["com.dongclaw.backend.module.system.model.SystemStatusResponse"];
type OperationLog = S["com.dongclaw.backend.module.auth.model.response.AdminOperationLogResponse"];
type Setting = S["com.dongclaw.backend.module.system.model.SystemMetadataModels.Setting"];

export const operationDefinitions: readonly ResourceDefinition[] = [
  {
    key: "system-status",
    title: "系统状态",
    description: "查看后端、数据库、AI、支付、消息、聊天渠道和客户端发布等依赖状态。",
    views: [
      {
        key: "status",
        label: "依赖状态",
        columns: ["依赖", "检查时间", "耗时", "最近成功", "连续失败", "关联异常", "后端版本"],
        async load() {
          const r = await api.GET("/api/admin/v1/system/status");
          return mapItems<SystemStatus>(dataOf(r, "系统状态加载失败。"), (i) => ({
            id: fallback(i.dependency),
            cells: [
              fallback(i.dependency),
              formatDateTime(i.checkedAt),
              fallback(i.latency),
              formatDateTime(i.lastSucceededAt),
              formatInteger(i.continuousFailures),
              fallback(i.exceptionId),
              fallback(i.backendVersion),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
    ],
  },
  {
    key: "operation-logs",
    title: "操作记录",
    description: "追溯管理员高影响操作的对象、前后值、原因、请求编号和配置版本。",
    views: [
      {
        key: "logs",
        label: "操作记录",
        columns: ["操作时间", "对象", "变更前", "变更后", "原因", "登录 IP", "请求编号", "配置版本"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/operation-logs", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "operatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<OperationLog>(r, "操作记录加载失败。", (i) => ({
            id: fallback(i.requestId),
            cells: [
              formatDateTime(i.operatedAt),
              fallback(i.object),
              fallback(i.before),
              fallback(i.after),
              fallback(i.reason),
              fallback(i.loginIp),
              fallback(i.requestId),
              fallback(i.configurationVersion),
            ],
            status: fallback(i.result),
            statusTone: toneOf(i.result),
          }));
        },
      },
    ],
  },
  {
    key: "settings",
    title: "基础设置",
    description: "查看并维护系统分组设置、说明和乐观锁版本。",
    views: [
      {
        key: "settings",
        label: "系统设置",
        columns: ["分组", "设置键", "当前值", "说明", "更新时间", "版本"],
        async load() {
          const r = await api.GET("/api/admin/v1/system/settings");
          return mapItems<Setting>(dataOf(r, "系统设置加载失败。"), (i) => ({
            id: fallback(i.key),
            cells: [fallback(i.group), fallback(i.key), fallback(i.value), fallback(i.description), formatDateTime(i.updatedAt), fallback(i.version)],
          }));
        },
      },
    ],
  },
];
