import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import { fallback, formatDateTime } from "@/utils/format";
import type { ResourceDefinition } from "../display";
import { toneOf } from "../display";
import { pageOf } from "./helpers";

type Item = components["schemas"]["com.dongclaw.backend.module.exception.model.ExceptionModels.ListItem"];

export const dataDefinitions: readonly ResourceDefinition[] = [
  {
    key: "exceptions",
    title: "异常中心",
    description: "集中查看支付回调、到账状态和 AI 任务结算异常，并保留真实处理记录。",
    notice: "当前后端仅产生三类异常；其余扣费类异常等待后端补充，页面不会生成替代记录。",
    views: [
      {
        key: "exceptions",
        label: "异常记录",
        columns: ["异常编号", "类型", "级别", "关联对象", "影响", "发生时间", "建议操作"],
        keywordPlaceholder: "当前接口暂不支持关键词筛选",
        statusOptions: [
          { label: "待处理", value: "OPEN" },
          { label: "处理中", value: "WATCHING" },
          { label: "已解决", value: "RESOLVED" },
          { label: "已忽略", value: "IGNORED" },
        ],
        async load(parameters) {
          const result = await api.GET("/api/admin/v1/exceptions", {
            params: {
              query: {
                pageNo: parameters.pageNo,
                pageSize: parameters.pageSize,
                sortBy: "occurredAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<Item>(result, "异常列表加载失败。", (item) => ({
            id: fallback(item.exceptionId),
            cells: [
              fallback(item.exceptionId),
              fallback(item.type),
              fallback(item.level),
              fallback(item.relatedObject),
              fallback(item.impact),
              formatDateTime(item.occurredAt),
              fallback(item.suggestedAction),
            ],
            status: fallback(item.status),
            statusTone: toneOf(item.status),
            detailPath: `/exceptions/${item.exceptionId}`,
          }));
        },
      },
    ],
  },
];
