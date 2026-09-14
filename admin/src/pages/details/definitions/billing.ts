import { api } from "@/api/core/http";
import { ApiError, unwrap } from "@/api/core/errors";
import { toneOf } from "@/pages/resources/display";
import { fallback, formatDateTime, formatFen, formatInteger } from "@/utils/format";
import type { DetailData, DetailPair } from "../detail-types";

function requireOk(status: number, message: string): void {
  if (status >= 400) throw new ApiError({ status, code: "BILLING_DETAIL_FAILED", message });
}

function detail(
  id: string,
  title: string,
  description: string,
  status: string,
  backPath: string,
  items: readonly DetailPair[],
): DetailData {
  return { id, title, description, status, statusTone: toneOf(status), backPath, sections: [{ title: "业务详情", items }], actions: [] };
}

export async function loadPaymentChannel(channelCode: string): Promise<DetailData> {
  if (channelCode !== "WECHAT_PAY" && channelCode !== "ALIPAY") throw new Error("支付渠道编码无效。");
  const result = await api.GET("/api/admin/v1/payment-channels/{channelCode}", { params: { path: { channelCode } } });
  requireOk(result.response.status, "支付渠道详情加载失败。");
  const item = unwrap(result.data, result.response.status);
  return detail(channelCode, `支付渠道 ${channelCode}`, "渠道运行状态、真实校验结果和当前生效配置。", fallback(item.configurationStatus), "/billing/payments", [
    { label: "运行环境", value: fallback(item.environment) },
    { label: "允许创建订单", value: item.createOrderEnabled ? "是" : "否" },
    { label: "允许退款", value: item.refundEnabled ? "是" : "否" },
    { label: "最近校验", value: formatDateTime(item.lastValidatedAt) },
    { label: "最近支付", value: formatDateTime(item.lastPaymentAt) },
    { label: "最近回调", value: formatDateTime(item.lastCallbackAt) },
    { label: "今日订单", value: formatInteger(item.todayOrders) },
    { label: "成功率", value: fallback(item.successRate) },
    { label: "证书到期", value: formatDateTime(item.certificateExpiresAt) },
    { label: "生效版本", value: fallback(item.activeVersion) },
  ]);
}

export async function loadPaymentCallback(callbackId: string): Promise<DetailData> {
  const result = await api.GET("/api/admin/v1/payment-callbacks/{callbackId}", { params: { path: { callbackId } } });
  requireOk(result.response.status, "支付回调详情加载失败。");
  const item = unwrap(result.data, result.response.status);
  return detail(callbackId, `支付回调 ${callbackId}`, "签名、渠道事件、本地订单和幂等处理结果可以相互追溯。", fallback(item.processingStatus), "/billing/payments", [
    { label: "渠道", value: fallback(item.channelCode) },
    { label: "配置编号", value: fallback(item.configurationId) },
    { label: "本地订单编号", value: fallback(item.orderId) },
    { label: "渠道事件编号", value: fallback(item.providerEventId) },
    { label: "渠道订单编号", value: fallback(item.providerOrderId) },
    { label: "商户订单号", value: fallback(item.merchantOrderNumber) },
    { label: "事件类型", value: fallback(item.eventType) },
    { label: "金额", value: formatFen(item.amountFen) },
    { label: "签名验证", value: item.signatureValid ? "有效" : "无效" },
    { label: "载荷摘要", value: fallback(item.payloadSha256) },
    { label: "处理代码", value: fallback(item.processingCode) },
    { label: "处理说明", value: fallback(item.processingMessage) },
    { label: "支付时间", value: formatDateTime(item.paidAt) },
    { label: "处理时间", value: formatDateTime(item.processedAt) },
    { label: "接收时间", value: formatDateTime(item.createdAt) },
  ]);
}

export async function loadReconciliation(reconciliationId: string): Promise<DetailData> {
  const result = await api.GET("/api/admin/v1/reconciliations/{reconciliationId}", { params: { path: { reconciliationId } } });
  requireOk(result.response.status, "支付对账详情加载失败。");
  const item = unwrap(result.data, result.response.status);
  return detail(reconciliationId, `支付对账 ${reconciliationId}`, "该记录比对支付渠道账单与本地充值订单，不是积分成本核对。", fallback(item.status), "/billing/payments", [
    { label: "渠道", value: fallback(item.channelCode) },
    { label: "配置编号", value: fallback(item.configurationId) },
    { label: "对账日期", value: fallback(item.date) },
    { label: "渠道记录数", value: formatInteger(item.providerRecordCount) },
    { label: "本地记录数", value: formatInteger(item.localRecordCount) },
    { label: "差异数量", value: formatInteger(item.mismatchCount) },
    { label: "渠道总金额", value: formatFen(item.providerTotalFen) },
    { label: "本地总金额", value: formatFen(item.localTotalFen) },
    { label: "结果代码", value: fallback(item.resultCode) },
    { label: "结果说明", value: fallback(item.resultMessage) },
    { label: "开始时间", value: formatDateTime(item.startedAt) },
    { label: "完成时间", value: formatDateTime(item.completedAt) },
  ]);
}

export async function loadInvoice(requestId: string): Promise<DetailData> {
  const result = await api.GET("/api/admin/v1/invoice-requests/{requestId}", { params: { path: { requestId } } });
  requireOk(result.response.status, "发票申请详情加载失败。");
  const item = unwrap(result.data, result.response.status);
  return detail(requestId, `发票申请 ${requestId}`, "真实发票号码、文件登记和退款红冲记录由后端业务关系约束。", fallback(item.status), "/billing/invoices", [
    { label: "用户编号", value: fallback(item.userId) },
    { label: "订单编号", value: fallback(item.orderNumber ?? item.orderId) },
    { label: "可开票金额", value: formatFen(item.invoiceableAmount) },
    { label: "发票类型", value: fallback(item.invoiceType) },
    { label: "发票抬头", value: fallback(item.title) },
    { label: "税号", value: fallback(item.taxNumber) },
    { label: "收件邮箱", value: fallback(item.recipientEmail) },
    { label: "申请时间", value: formatDateTime(item.requestedAt) },
    { label: "受理时间", value: formatDateTime(item.acceptedAt) },
    { label: "发票号码", value: fallback(item.invoiceNumber) },
    { label: "开票时间", value: formatDateTime(item.issuedAt) },
    { label: "红冲状态", value: fallback(item.reversalStatus) },
    { label: "资源版本", value: fallback(item.version) },
  ]);
}
