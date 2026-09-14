import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import { fallback, formatDateTime, formatFen, formatInteger } from "@/utils/format";
import type { ResourceDefinition } from "../../display";
import { toneOf } from "../../display";
import { pageOf } from "../helpers";

type S = components["schemas"];
type Package = S["com.dongclaw.backend.module.payment.model.response.RechargePackageResponse"];
type Gift = S["com.dongclaw.backend.module.point.model.GiftRuleModels.Response"];

export const commerceDefinitions: readonly ResourceDefinition[] = [
  {
    key: "packages",
    title: "套餐与赠送",
    description: "管理充值套餐与赠送规则的版本、生效范围和发布状态。",
    primaryAction: "创建套餐草稿",
    views: [
      {
        key: "packages",
        label: "充值套餐",
        columns: ["套餐编号", "套餐名称", "价格", "基础积分", "赠送积分", "总积分", "推荐", "限购", "生效时间", "版本"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/recharge-packages", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<Package>(r, "充值套餐加载失败。", (i) => ({
            id: fallback(i.packageId),
            cells: [
              fallback(i.packageId),
              fallback(i.title),
              formatFen(i.priceFen),
              formatInteger(i.basePoints),
              formatInteger(i.bonusPoints),
              formatInteger(i.totalPoints),
              i.recommended ? "是" : "否",
              formatInteger(i.purchaseLimitPerUser),
              formatDateTime(i.effectiveAt),
              fallback(i.packageVersion),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
            actionData: new Map([["version", String(i.version ?? "")]]),
          }));
        },
      },
      {
        key: "gifts",
        label: "赠送规则",
        columns: ["规则编号", "名称", "类型", "赠送积分", "开始时间", "结束时间", "每人上限", "版本"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/gift-rules", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<Gift>(r, "赠送规则加载失败。", (i) => ({
            id: fallback(i.ruleId),
            cells: [
              fallback(i.ruleId),
              fallback(i.name),
              fallback(i.type),
              formatInteger(i.giftPoints),
              formatDateTime(i.startsAt),
              formatDateTime(i.endsAt),
              formatInteger(i.perUserLimit),
              fallback(i.ruleVersion),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
    ],
  },
];
