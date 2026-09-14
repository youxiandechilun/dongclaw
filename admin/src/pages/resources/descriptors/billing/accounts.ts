import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import { fallback, formatDateTime, formatFen, formatInteger } from "@/utils/format";
import type { ResourceDefinition } from "../../display";
import { toneOf } from "../../display";
import { pageOf } from "../helpers";

type S = components["schemas"];
type User = S["com.dongclaw.backend.module.user.model.response.AdminUserListItemResponse"];
type Order = S["com.dongclaw.backend.module.payment.model.response.admin.AdminRechargeOrderResponse"];
type Point = S["com.dongclaw.backend.module.point.model.response.PointTransactionListItemResponse"];

function userStatus(value?: string): "ACTIVE" | "FROZEN" | "CLOSED" | undefined {
  return value === "ACTIVE" || value === "FROZEN" || value === "CLOSED" ? value : undefined;
}

export const accountDefinitions: readonly ResourceDefinition[] = [
  {
    key: "users",
    title: "用户列表",
    description: "按脱敏联系方式、状态和公开编号查询用户，关联查看积分、充值和任务概况。",
    views: [
      {
        key: "users",
        label: "用户",
        columns: ["用户编号", "联系方式", "可用积分", "累计充值", "累计消费积分", "任务数", "注册时间", "最近活跃"],
        keywordPlaceholder: "用户编号、手机号或邮箱",
        statusOptions: [
          { label: "正常", value: "ACTIVE" },
          { label: "冻结", value: "FROZEN" },
          { label: "已注销", value: "CLOSED" },
        ],
        async load(p) {
          const r = await api.GET("/api/admin/v1/users", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                keyword: p.keyword,
                status: userStatus(p.status),
                sortBy: "createdAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<User>(r, "用户列表加载失败。", (i) => ({
            id: fallback(i.userId),
            cells: [
              fallback(i.userId),
              fallback(i.phoneMasked ?? i.emailMasked),
              formatInteger(i.availablePoints),
              formatFen(i.totalRechargeFen),
              formatInteger(i.totalConsumedPoints),
              formatInteger(i.taskCount),
              formatDateTime(i.createdAt),
              formatDateTime(i.lastActiveAt),
            ],
            status: fallback(i.statusLabel ?? i.status),
            statusTone: toneOf(i.status),
            detailPath: `/users/${i.userId}`,
          }));
        },
      },
    ],
  },
  {
    key: "orders",
    title: "充值订单",
    description: "查看微信支付与支付宝充值订单、支付结果、积分到账和退款状态。",
    views: [
      {
        key: "orders",
        label: "充值订单",
        columns: ["订单编号", "用户编号", "金额", "基础积分", "赠送积分", "支付渠道", "渠道订单号", "到账状态", "创建时间", "支付时间"],
        keywordPlaceholder: "订单号、渠道订单号或用户编号",
        async load(p) {
          const r = await api.GET("/api/admin/v1/recharge-orders", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                keyword: p.keyword,
              },
            },
          });
          return pageOf<Order>(r, "充值订单加载失败。", (i) => ({
            id: fallback(i.orderId),
            cells: [
              fallback(i.orderId),
              fallback(i.userId),
              formatFen(i.amount),
              formatInteger(i.basePoints),
              formatInteger(i.giftPoints),
              fallback(i.paymentChannel),
              fallback(i.channelOrderId),
              fallback(i.creditStatus),
              formatDateTime(i.createdAt),
              formatDateTime(i.paidAt),
            ],
            status: fallback(i.paymentStatus),
            statusTone: toneOf(i.paymentStatus),
            detailPath: `/billing/orders/${i.orderId}`,
          }));
        },
      },
    ],
  },
  {
    key: "points",
    title: "积分流水",
    description: "追踪充值、赠送、任务预留、结算、返还、退款和人工调整流水。",
    views: [
      {
        key: "points",
        label: "积分流水",
        columns: ["流水编号", "用户编号", "类型", "变动积分", "变动后余额", "来源", "关联对象", "说明", "发生时间"],
        keywordPlaceholder: "输入用户编号",
        async load(p) {
          const r = await api.GET("/api/admin/v1/point-transactions", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                userId: p.keyword,
                sortBy: "createdAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<Point>(r, "积分流水加载失败。", (i) => ({
            id: fallback(i.transactionId),
            cells: [
              fallback(i.transactionId),
              fallback(i.userId),
              fallback(i.type),
              formatInteger(i.changeAmount),
              formatInteger(i.balanceAfter),
              fallback(i.source),
              fallback(i.relatedObjectId),
              fallback(i.description),
              formatDateTime(i.createdAt),
            ],
            status: fallback(i.type),
            statusTone: toneOf(i.type),
          }));
        },
      },
    ],
  },
];
