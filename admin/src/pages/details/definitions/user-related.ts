import * as detailApi from "@/api/modules/details";
import { fallback, formatDateTime, formatFen, formatInteger } from "@/utils/format";
import type { DetailAction, DetailPair, DetailTable } from "../detail-types";
import { reasonField, required } from "./common";

interface RelatedData {
  readonly summary: readonly DetailPair[];
  readonly tables: readonly DetailTable[];
  readonly actions: readonly DetailAction[];
}

function total(value?: string): number {
  return Number(value ?? 0);
}

function freezeAction(userId: string, binding: detailApi.DeviceBinding): DetailAction {
  const bindingId = fallback(binding.bindingId);
  return {
    key: `freeze-device-${bindingId}`,
    label: "冻结旧授权",
    description: "冻结丢失或损坏 U 盘的账户授权，旧 U 盘中的本地内容不会被后台读取或删除。",
    recovery: "用户账户和积分保留；核对身份后可创建新 U 盘重新绑定批准。",
    tone: "danger",
    confirmationText: bindingId,
    fields: [reasonField()],
    execute: (values) => detailApi.freezeDeviceBinding(userId, bindingId, required(values, "reason", "冻结原因")),
  };
}

function rebindingAction(userId: string, frozenBindings: readonly detailApi.DeviceBinding[]): DetailAction {
  return {
    key: "approve-device-rebinding",
    label: "批准重新绑定",
    description: "仅在旧授权已冻结且身份核验完成后，允许用户在新 U 盘重新激活。",
    recovery: "批准有有效期且保留审计记录；过期后需重新核验并创建新批准。",
    tone: "danger",
    confirmationText: "required",
    fields: [
      {
        key: "sourceBindingId",
        label: "已冻结旧授权",
        placeholder: "选择需要重新绑定的旧授权",
        type: "select",
        required: true,
        options: frozenBindings.map((binding) => ({
          label: `${binding.factoryCodeMasked || "未知设备"} · ${formatDateTime(binding.boundAt)}`,
          value: fallback(binding.bindingId),
        })),
      },
      { key: "validHours", label: "批准有效小时", placeholder: "留空使用后端默认值", type: "number" },
      reasonField(),
    ],
    async execute(values) {
      const rawHours = values.get("validHours")?.trim();
      const validHours = rawHours ? Number(rawHours) : undefined;
      if (validHours !== undefined && (!Number.isInteger(validHours) || validHours <= 0)) throw new Error("批准有效小时必须是正整数。");
      const approval = await detailApi.approveDeviceRebinding(
        userId,
        required(values, "sourceBindingId", "旧授权编号"),
        required(values, "reason", "批准原因"),
        validHours,
      );
      return `重新绑定批准已创建，有效至 ${formatDateTime(approval.expiresAt)}。`;
    },
  };
}

export async function loadUserRelated(userId: string): Promise<RelatedData> {
  const [orders, points, tasks, skills, bindings, summary] = await Promise.all([
    detailApi.loadUserOrders(userId),
    detailApi.loadUserPoints(userId),
    detailApi.loadUserTasks(userId),
    detailApi.loadUserSkills(userId),
    detailApi.loadDeviceBindings(userId),
    detailApi.loadCustomAssistantSummary(userId),
  ]);
  const tables: DetailTable[] = [
    {
      key: "orders",
      title: "充值订单",
      columns: ["订单编号", "金额", "支付渠道", "支付状态", "到账状态", "退款状态", "创建时间"],
      rows: (orders.items ?? []).map((item) => ({
        id: fallback(item.orderId),
        cells: [fallback(item.orderId), formatFen(item.amount), fallback(item.paymentChannel), fallback(item.paymentStatus), fallback(item.creditStatus), fallback(item.refundStatus), formatDateTime(item.createdAt)],
        detailPath: `/billing/orders/${item.orderId}`,
      })),
      total: total(orders.total),
      note: "显示最近 20 条；完整跨页查询请进入充值订单页面。",
    },
    {
      key: "points",
      title: "积分流水",
      columns: ["流水编号", "类型", "变动积分", "变动后余额", "来源", "关联对象", "发生时间"],
      rows: (points.items ?? []).map((item) => ({
        id: fallback(item.transactionId),
        cells: [fallback(item.transactionId), fallback(item.type), formatInteger(item.changeAmount), formatInteger(item.balanceAfter), fallback(item.source), fallback(item.relatedObjectId), formatDateTime(item.createdAt)],
      })),
      total: total(points.total),
      note: "显示最近 20 条；流水只追加反向记录，不提供编辑和删除。",
    },
    {
      key: "tasks",
      title: "任务记录",
      columns: ["任务编号", "任务类型", "助手", "状态", "结算积分", "创建时间"],
      rows: (tasks.items ?? []).map((item) => ({
        id: fallback(item.taskId),
        cells: [fallback(item.taskId), fallback(item.taskType), "已关联 dong虾", fallback(item.status), formatInteger(item.settledPoints), formatDateTime(item.createdAt)],
        detailPath: `/ai/tasks/${item.taskId}`,
      })),
      total: total(tasks.total),
      note: "显示最近 20 条，仅含任务元数据，不包含用户完整输入和本地文件。",
    },
    {
      key: "devices",
      title: "U 盘授权绑定",
      columns: ["绑定编号", "设备编号", "工厂码摘要", "绑定状态", "设备状态", "绑定时间", "冻结原因"],
      rows: bindings.map((item) => ({
        id: fallback(item.bindingId),
        cells: [fallback(item.bindingId), fallback(item.deviceId), fallback(item.factoryCodeMasked), fallback(item.status), fallback(item.deviceStatus), formatDateTime(item.boundAt), fallback(item.frozenReason)],
        actions: item.status === "ACTIVE" ? [freezeAction(userId, item)] : [],
      })),
      total: bindings.length,
    },
    {
      key: "skills",
      title: "Skill 安装记录",
      columns: ["安装编号", "Skill", "安装版本", "最新版本", "自定义 dong虾", "状态", "完成时间"],
      rows: (skills.items ?? []).map((item) => ({
        id: fallback(item.installationId),
        cells: [fallback(item.installationId), item.skillName || "未命名 Skill", fallback(item.version), fallback(item.latestVersion), item.assistantName || "未命名 dong虾", fallback(item.status), formatDateTime(item.completedAt)],
      })),
      total: total(skills.total),
      note: "Skill 大厅安装只关联用户自定义 dong虾。",
    },
  ];
  return {
    summary: [
      { label: "自定义 dong虾总数", value: formatInteger(summary.totalAssistants) },
      { label: "活跃自定义 dong虾", value: formatInteger(summary.activeAssistants) },
      { label: "Skill 安装总数", value: formatInteger(summary.totalInstalledSkills) },
      { label: "活跃 Skill 安装", value: formatInteger(summary.activeInstalledSkills) },
      { label: "自定义任务总数", value: formatInteger(summary.totalTasks) },
      { label: "任务成功率", value: fallback(summary.taskSuccessRate) },
    ],
    tables,
    actions: bindings.some((item) => item.status === "FROZEN")
      ? [rebindingAction(userId, bindings.filter((item) => item.status === "FROZEN"))]
      : [],
  };
}
