import * as detailApi from "@/api/modules/details";
import { fallback, formatDateTime, formatFen, formatInteger } from "@/utils/format";
import { toneOf } from "@/pages/resources/display";
import type { DetailAction, DetailData } from "../detail-types";
import { idempotencyKey, reasonField, required } from "./common";

export async function loadOrder(id: string): Promise<DetailData> {
  const order = await detailApi.loadOrder(id);
  const actions: DetailAction[] = [];
  if (order.paymentStatus === "PAID" || order.paymentStatus === "CREDITED")
    actions.push({
      key: "refund",
      label: "发起退款",
      description: "向原支付渠道发起真实退款，并进入退款与积分回收流程。",
      recovery: "退款提交后不能由前端撤销；异常需在退款与对账记录中处理。",
      tone: "danger",
      confirmationText: id,
      fields: [reasonField()],
      async execute(values) {
        const refund = await detailApi.refundOrder(id, required(values, "reason", "退款原因"), idempotencyKey(values));
        return `退款已提交，当前状态 ${fallback(refund.status)}。待确认时可直接使用“同步退款结果”。`;
      },
    });
  if ((order.refundStatus === "REFUNDING" || order.refundStatus === "PROVIDER_PENDING") && order.latestRefundId)
    actions.push({
      key: "synchronize-refund",
      label: "同步退款结果",
      description: "主动向原支付渠道查询待确认退款；暂未查到时积分继续保持冻结。",
      recovery: "同步不会重复退款；渠道仍未确认时保持当前待确认状态。",
      tone: "warning",
      fields: [],
      async execute() {
        const refund = await detailApi.synchronizeRefund(order.latestRefundId!);
        return `退款结果同步完成，当前状态 ${fallback(refund.status)}。`;
      },
    });
  return {
    id,
    title: "充值订单详情",
    description: "支付金额、积分到账和退款状态分别展示，避免把渠道支付成功误认为积分已经到账。",
    status: fallback(order.paymentStatus),
    statusTone: toneOf(order.paymentStatus),
    backPath: "/billing/orders",
    sections: [
      {
        title: "订单信息",
        items: [
          { label: "用户编号", value: fallback(order.userId) },
          { label: "金额", value: formatFen(order.amount) },
          { label: "基础积分", value: formatInteger(order.basePoints) },
          { label: "赠送积分", value: formatInteger(order.giftPoints) },
          { label: "创建时间", value: formatDateTime(order.createdAt) },
        ],
      },
      {
        title: "支付与到账",
        items: [
          { label: "支付渠道", value: fallback(order.paymentChannel) },
          { label: "渠道订单号", value: fallback(order.channelOrderId) },
          { label: "支付状态", value: fallback(order.paymentStatus) },
          { label: "到账状态", value: fallback(order.creditStatus) },
          { label: "支付时间", value: formatDateTime(order.paidAt) },
          { label: "退款状态", value: fallback(order.refundStatus) },
        ],
      },
    ],
    actions,
  };
}

export async function loadTask(id: string): Promise<DetailData> {
  const detail = await detailApi.loadTask(id);
  const task = detail.task;
  const actions: DetailAction[] = [];
  if (task?.status === "FAILED")
    actions.push({
      key: "retry",
      label: "重试任务",
      description: "使用原任务上下文创建合法重试，后端通过幂等键防止重复创建。",
      recovery: "新任务会记录 retryOfTaskId，原失败任务保持不变。",
      tone: "warning",
      confirmationText: id,
      fields: [],
      execute: (values) => detailApi.retryTask(id, idempotencyKey(values)),
    });
  if (Number(task?.settledPoints ?? 0) > 0 && Number(task?.refundedPoints ?? 0) === 0)
    actions.push({
      key: "refund",
      label: "返还任务积分",
      description: "为该任务执行真实积分返还，不能重复返还。",
      recovery: "如返还有误，应通过用户积分调整建立反向流水，不删除原记录。",
      tone: "danger",
      confirmationText: id,
      fields: [
        {
          key: "points",
          label: "返还积分",
          placeholder: `最多 ${fallback(task?.settledPoints)}`,
          type: "number",
          required: true,
        },
        reasonField(),
      ],
      execute: (values) =>
        detailApi.refundTaskPoints(
          id,
          required(values, "points", "返还积分"),
          required(values, "reason", "返还原因"),
          idempotencyKey(values),
        ),
    });
  return {
    id,
    title: "AI 任务详情",
    description: "展示任务创建时记录的连接、模型、场景路由和积分规则版本，后续配置变更不改写历史。",
    status: fallback(task?.status),
    statusTone: toneOf(task?.status),
    backPath: "/ai/tasks",
    sections: [
      {
        title: "任务概况",
        items: [
          { label: "用户编号", value: fallback(task?.userId) },
          {
            label: "助手",
            value: fallback(task?.assistantCode ?? task?.assistantId),
          },
          { label: "任务类型", value: fallback(task?.taskType) },
          { label: "输入类型", value: fallback(task?.inputType) },
          { label: "客户端版本", value: fallback(task?.clientVersion) },
          { label: "创建时间", value: formatDateTime(task?.createdAt) },
          { label: "完成时间", value: formatDateTime(task?.completedAt) },
        ],
      },
      {
        title: "路由与模型",
        items: [
          {
            label: "连接配置版本",
            value: fallback(task?.connectionConfigurationId),
          },
          { label: "模型", value: fallback(task?.modelName ?? task?.modelId) },
          { label: "场景路由版本", value: fallback(task?.sceneRouteId) },
          { label: "积分规则版本", value: fallback(task?.billingRuleId) },
          { label: "上游任务编号", value: fallback(task?.providerTaskId) },
          { label: "尝试次数", value: formatInteger(task?.attemptNumber) },
        ],
      },
      {
        title: "积分与执行",
        items: [
          { label: "预留积分", value: formatInteger(task?.reservedPoints) },
          { label: "结算积分", value: formatInteger(task?.settledPoints) },
          { label: "已退积分", value: formatInteger(task?.refundedPoints) },
          { label: "阶段数量", value: formatInteger(detail.stages?.length) },
          {
            label: "用量记录",
            value: formatInteger(detail.usageRecords?.length),
          },
          {
            label: "错误",
            value: fallback(task?.errorMessage ?? task?.errorCode),
          },
        ],
      },
    ],
    actions,
  };
}
