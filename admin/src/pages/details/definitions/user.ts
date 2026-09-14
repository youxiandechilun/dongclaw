import * as detailApi from "@/api/modules/details";
import { fallback, formatDateTime, formatFen, formatInteger } from "@/utils/format";
import { toneOf } from "@/pages/resources/display";
import type { DetailAction, DetailData } from "../detail-types";
import { idempotencyKey, reasonField, required } from "./common";
import { loadUserRelated } from "./user-related";

function userActions(user: detailApi.UserDetail, userId: string): readonly DetailAction[] {
  const allowed = new Set(user.allowedActions ?? []);
  const actions: DetailAction[] = [];
  if (allowed.has("FREEZE"))
    actions.push({
      key: "freeze",
      label: "冻结用户",
      description: "冻结后该用户不能继续登录或发起新任务。",
      recovery: "核实后可通过“解除冻结”恢复。",
      tone: "danger",
      confirmationText: userId,
      fields: [reasonField()],
      execute: (values) => detailApi.freezeUser(userId, required(values, "reason", "操作原因")),
    });
  if (allowed.has("UNFREEZE"))
    actions.push({
      key: "unfreeze",
      label: "解除冻结",
      description: "恢复该用户登录和发起任务的能力。",
      recovery: "如仍存在风险，可再次冻结并记录新原因。",
      tone: "warning",
      confirmationText: userId,
      fields: [reasonField()],
      execute: (values) => detailApi.unfreezeUser(userId, required(values, "reason", "操作原因")),
    });
  if (allowed.has("ADJUST_POINTS"))
    actions.push({
      key: "points",
      label: "人工调整积分",
      description: "直接变更用户可用积分，正数增加、负数扣减。",
      recovery: "如操作有误，应新建反向调整，原流水不会删除。",
      tone: "danger",
      confirmationText: userId,
      fields: [
        {
          key: "pointsDelta",
          label: "积分变动",
          placeholder: "例如 100 或 -100",
          type: "number",
          required: true,
        },
        {
          key: "businessReference",
          label: "业务依据",
          placeholder: "工单号、对账编号或其他可追溯依据",
          required: true,
        },
        reasonField(),
      ],
      execute: (values) =>
        detailApi.adjustPoints(userId, idempotencyKey(values), {
          pointsDelta: required(values, "pointsDelta", "积分变动"),
          businessReference: required(values, "businessReference", "业务依据"),
          reason: required(values, "reason", "操作原因"),
          accountVersion: fallback(user.pointAccountVersion),
        }),
    });
  return actions;
}

export async function loadUser(id: string): Promise<DetailData> {
  const [user, related] = await Promise.all([detailApi.loadUser(id), loadUserRelated(id)]);
  return {
    id,
    title: "用户详情",
    description: "联系方式始终脱敏；关联数据通过独立标签页查询，不返回用户本地会话正文。",
    status: fallback(user.statusLabel ?? user.status),
    statusTone: toneOf(user.status),
    backPath: "/users",
    sections: [
      {
        title: "账户概况",
        items: [
          { label: "手机号", value: fallback(user.phoneMasked) },
          { label: "邮箱", value: fallback(user.emailMasked) },
          { label: "状态原因", value: fallback(user.statusReason) },
          { label: "注册时间", value: formatDateTime(user.createdAt) },
          { label: "最近活跃", value: formatDateTime(user.lastActiveAt) },
        ],
      },
      {
        title: "积分与业务",
        items: [
          { label: "可用积分", value: formatInteger(user.availablePoints) },
          { label: "积分账户版本", value: fallback(user.pointAccountVersion) },
          { label: "累计充值", value: formatFen(user.totalRechargeFen) },
          {
            label: "累计消费积分",
            value: formatInteger(user.totalConsumedPoints),
          },
          { label: "任务数量", value: formatInteger(user.taskCount) },
        ],
      },
      {
        title: "自定义 dong虾汇总",
        items: related.summary,
      },
      {
        title: "版本与能力",
        items: [
          { label: "资源版本", value: fallback(user.version) },
          {
            label: "允许操作",
            value: user.allowedActions?.join("、") ?? "仅查看",
          },
        ],
      },
    ],
    tables: related.tables,
    actions: [...userActions(user, id), ...related.actions],
  };
}
