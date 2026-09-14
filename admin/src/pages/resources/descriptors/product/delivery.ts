import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import { fallback, formatDateTime, formatInteger } from "@/utils/format";
import type { ResourceDefinition } from "../../display";
import { toneOf } from "../../display";
import { pageOf } from "../helpers";

type S = components["schemas"];
type Release = S["com.dongclaw.backend.module.release.model.ClientReleaseResponses.AdminRelease"];
type Legal = S["com.dongclaw.backend.module.content.model.ContentResponses.AdminLegal"];
type Announcement = S["com.dongclaw.backend.module.content.model.ContentResponses.AdminAnnouncement"];

export const deliveryDefinitions: readonly ResourceDefinition[] = [
  {
    key: "releases",
    title: "客户端版本",
    description: "登记、验证、发布和暂停 Windows 客户端版本，展示包摘要、签名与运行质量。",
    primaryAction: "创建客户端版本",
    views: [
      {
        key: "releases",
        label: "版本列表",
        columns: ["版本编号", "版本号", "渠道", "最低版本", "强制更新", "包大小", "文件摘要", "签名", "用户数", "崩溃率", "任务失败率", "发布时间"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/client-releases", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "createdAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<Release>(r, "客户端版本加载失败。", (i) => ({
            id: fallback(i.releaseId),
            cells: [
              fallback(i.releaseId),
              fallback(i.version),
              fallback(i.channel),
              fallback(i.minimumVersion),
              i.forcedUpdate ? "是" : "否",
              `${formatInteger(i.packageSize)} B`,
              fallback(i.fileDigest),
              fallback(i.signatureStatus),
              formatInteger(i.users),
              fallback(i.crashRate),
              fallback(i.taskFailureRate),
              formatDateTime(i.publishedAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
            detailPath: `/product/releases/${i.releaseId}`,
          }));
        },
      },
    ],
  },
  {
    key: "content",
    title: "协议与公告",
    description: "维护协议、隐私政策、充值退款规则与客户端公告的版本和触达范围。",
    views: [
      {
        key: "legal",
        label: "协议文档",
        columns: ["文档编号", "类型", "标题", "版本", "摘要", "受众", "重新确认", "客户端版本", "生效时间", "发布时间"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/legal-documents", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<Legal>(r, "协议文档加载失败。", (i) => ({
            id: fallback(i.documentId),
            cells: [
              fallback(i.documentId),
              fallback(i.type),
              fallback(i.title),
              fallback(i.version),
              fallback(i.summary),
              fallback(i.audience),
              i.requiresReconfirmation ? "需要" : "不需要",
              fallback(i.clientVersion),
              formatDateTime(i.effectiveAt),
              formatDateTime(i.publishedAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
      {
        key: "announcements",
        label: "公告",
        columns: ["公告编号", "类型", "标题", "受众", "需要确认", "最低客户端", "展示开始", "展示结束", "预计触达", "发布时间"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/announcements", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<Announcement>(r, "公告加载失败。", (i) => ({
            id: fallback(i.announcementId),
            cells: [
              fallback(i.announcementId),
              fallback(i.type),
              fallback(i.title),
              fallback(i.audience),
              i.requiresAcknowledgement ? "需要" : "不需要",
              fallback(i.minimumClientVersion),
              formatDateTime(i.displayStartsAt),
              formatDateTime(i.displayEndsAt),
              formatInteger(i.expectedReach),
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
