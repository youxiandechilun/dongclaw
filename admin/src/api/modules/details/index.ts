import { api } from "@/api/core/http";
import { ApiError, unwrap } from "@/api/core/errors";
import type { components } from "@/api/generated/schema";

type S = components["schemas"];
export type UserDetail = S["com.dongclaw.backend.module.user.model.response.AdminUserDetailResponse"];
export type OrderDetail = S["com.dongclaw.backend.module.payment.model.response.admin.AdminRechargeOrderResponse"];
export type TaskDetail = S["com.dongclaw.backend.module.ai.model.response.task.AiTaskDetailResponse"];
export type SkillDetail = S["com.dongclaw.backend.module.skill.model.response.AdminSkillResponses.Detail"];
export type ReleaseDetail = S["com.dongclaw.backend.module.release.model.ClientReleaseResponses.AdminRelease"];
export type PaymentRefund = S["com.dongclaw.backend.module.payment.model.response.admin.PaymentRefundResponse"];
export type UserOrderPage = S["com.dongclaw.backend.common.api.PageResultCom.dongclaw.backend.module.payment.model.response.admin.AdminRechargeOrderResponse"];
export type UserPointPage = S["com.dongclaw.backend.common.api.PageResultCom.dongclaw.backend.module.point.model.response.PointTransactionListItemResponse"];
export type UserTaskPage = S["com.dongclaw.backend.common.api.PageResultCom.dongclaw.backend.module.ai.model.response.task.AiTaskResponse"];
export type UserSkillPage = S["com.dongclaw.backend.common.api.PageResultCom.dongclaw.backend.module.skill.model.response.AdminSkillResponses.UserInstallation"];
export type DeviceBinding = S["com.dongclaw.backend.module.user.model.response.DeviceBindingResponse"];
export type CustomAssistantSummary = S["com.dongclaw.backend.module.user.model.response.UserCustomAssistantSummaryResponse"];
type RebindingApproval = S["com.dongclaw.backend.module.user.model.response.DeviceRebindingApprovalResponse"];

function requireOk(status: number, message: string): void {
  if (status >= 400) throw new ApiError({ status, code: "DETAIL_OPERATION_FAILED", message });
}

export async function loadUser(userId: string): Promise<UserDetail> {
  const r = await api.GET("/api/admin/v1/users/{userId}", {
    params: { path: { userId } },
  });
  requireOk(r.response.status, "用户详情加载失败。");
  return unwrap(r.data, r.response.status);
}

export async function freezeUser(userId: string, reason: string): Promise<void> {
  const r = await api.POST("/api/admin/v1/users/{userId}/freeze", {
    params: { path: { userId } },
    body: { reason },
  });
  requireOk(r.response.status, "冻结用户失败。");
}

export async function unfreezeUser(userId: string, reason: string): Promise<void> {
  const r = await api.POST("/api/admin/v1/users/{userId}/unfreeze", {
    params: { path: { userId } },
    body: { reason },
  });
  requireOk(r.response.status, "解除冻结失败。");
}

export async function adjustPoints(
  userId: string,
  idempotencyKey: string,
  body: {
    readonly pointsDelta: string;
    readonly reason: string;
    readonly businessReference: string;
    readonly accountVersion: string;
  },
): Promise<void> {
  const r = await api.POST("/api/admin/v1/users/{userId}/point-adjustments", {
    params: {
      path: { userId },
      header: { "Idempotency-Key": idempotencyKey },
    },
    body,
  });
  requireOk(r.response.status, "积分调整失败。");
}

export async function loadUserOrders(userId: string): Promise<UserOrderPage> {
  const r = await api.GET("/api/admin/v1/users/{userId}/recharge-orders", {
    params: { path: { userId }, query: { pageNo: 1, pageSize: 20 } },
  });
  requireOk(r.response.status, "用户充值订单加载失败。");
  return unwrap(r.data, r.response.status);
}

export async function loadUserPoints(userId: string): Promise<UserPointPage> {
  const r = await api.GET("/api/admin/v1/users/{userId}/point-transactions", {
    params: { path: { userId }, query: { pageNo: 1, pageSize: 20, sortBy: "createdAt", sortDirection: "DESC" } },
  });
  requireOk(r.response.status, "用户积分流水加载失败。");
  return unwrap(r.data, r.response.status);
}

export async function loadUserTasks(userId: string): Promise<UserTaskPage> {
  const r = await api.GET("/api/admin/v1/users/{userId}/ai-tasks", {
    params: { path: { userId }, query: { pageNo: 1, pageSize: 20 } },
  });
  requireOk(r.response.status, "用户任务记录加载失败。");
  return unwrap(r.data, r.response.status);
}

export async function loadUserSkills(userId: string): Promise<UserSkillPage> {
  const r = await api.GET("/api/admin/v1/users/{userId}/skill-installations", {
    params: { path: { userId }, query: { pageNo: 1, pageSize: 20, sortBy: "updatedAt", sortDirection: "DESC" } },
  });
  requireOk(r.response.status, "用户 Skill 安装记录加载失败。");
  return unwrap(r.data, r.response.status);
}

export async function loadDeviceBindings(userId: string): Promise<readonly DeviceBinding[]> {
  const r = await api.GET("/api/admin/v1/users/{userId}/device-bindings", { params: { path: { userId } } });
  requireOk(r.response.status, "用户 U 盘授权绑定加载失败。");
  return unwrap(r.data, r.response.status);
}

export async function loadCustomAssistantSummary(userId: string): Promise<CustomAssistantSummary> {
  const r = await api.GET("/api/admin/v1/users/{userId}/custom-assistant-summary", { params: { path: { userId } } });
  requireOk(r.response.status, "用户自定义 dong虾汇总加载失败。");
  return unwrap(r.data, r.response.status);
}

export async function freezeDeviceBinding(userId: string, bindingId: string, reason: string): Promise<void> {
  const r = await api.POST("/api/admin/v1/users/{userId}/device-bindings/{bindingId}/freeze", {
    params: { path: { userId, bindingId } },
    body: { reason },
  });
  requireOk(r.response.status, "旧 U 盘授权冻结失败。");
}

export async function approveDeviceRebinding(userId: string, sourceBindingId: string, reason: string, validHours?: number): Promise<RebindingApproval> {
  const r = await api.POST("/api/admin/v1/users/{userId}/device-rebinding-approvals", {
    params: { path: { userId } },
    body: { sourceBindingId, reason, validHours },
  });
  requireOk(r.response.status, "U 盘重新绑定批准失败。");
  return unwrap(r.data, r.response.status);
}

export async function loadOrder(orderId: string): Promise<OrderDetail> {
  const r = await api.GET("/api/admin/v1/recharge-orders/{orderId}", {
    params: { path: { orderId } },
  });
  requireOk(r.response.status, "充值订单详情加载失败。");
  return unwrap(r.data, r.response.status);
}

export async function refundOrder(orderId: string, reason: string, idempotencyKey: string): Promise<PaymentRefund> {
  const r = await api.POST("/api/admin/v1/recharge-orders/{orderId}/refunds", {
    params: {
      path: { orderId },
      header: { "X-Idempotency-Key": idempotencyKey },
    },
    body: { reason },
  });
  requireOk(r.response.status, "退款申请失败。");
  return unwrap(r.data, r.response.status);
}

export async function synchronizeRefund(refundId: string): Promise<PaymentRefund> {
  const r = await api.POST("/api/admin/v1/payment-refunds/{refundId}/synchronize", {
    params: { path: { refundId } },
  });
  requireOk(r.response.status, "退款结果同步失败。");
  return unwrap(r.data, r.response.status);
}

export async function loadTask(taskId: string): Promise<TaskDetail> {
  const r = await api.GET("/api/admin/v1/ai-tasks/{taskId}", {
    params: { path: { taskId } },
  });
  requireOk(r.response.status, "任务详情加载失败。");
  return unwrap(r.data, r.response.status);
}

export async function retryTask(taskId: string, idempotencyKey: string): Promise<void> {
  const r = await api.POST("/api/admin/v1/ai-tasks/{taskId}/retries", {
    params: {
      path: { taskId },
      header: { "Idempotency-Key": idempotencyKey },
    },
  });
  requireOk(r.response.status, "任务重试失败。");
}

export async function refundTaskPoints(taskId: string, points: string, reason: string, idempotencyKey: string): Promise<void> {
  const r = await api.POST("/api/admin/v1/ai-tasks/{taskId}/point-refunds", {
    params: {
      path: { taskId },
      header: { "Idempotency-Key": idempotencyKey },
    },
    body: { points, reason },
  });
  requireOk(r.response.status, "任务积分返还失败。");
}

export async function loadSkill(skillId: string): Promise<SkillDetail> {
  const r = await api.GET("/api/admin/v1/skills/{skillId}", {
    params: { path: { skillId } },
  });
  requireOk(r.response.status, "Skill 详情加载失败。");
  return unwrap(r.data, r.response.status);
}

export async function pauseSkill(skillId: string): Promise<void> {
  const r = await api.POST("/api/admin/v1/skills/{skillId}/pause", {
    params: { path: { skillId } },
  });
  requireOk(r.response.status, "暂停 Skill 新安装失败。");
}

export async function removeSkill(skillId: string): Promise<void> {
  const r = await api.POST("/api/admin/v1/skills/{skillId}/remove", {
    params: { path: { skillId } },
  });
  requireOk(r.response.status, "下架 Skill 失败。");
}

export async function loadRelease(releaseId: string): Promise<ReleaseDetail> {
  const r = await api.GET("/api/admin/v1/client-releases/{releaseId}", {
    params: { path: { releaseId } },
  });
  requireOk(r.response.status, "客户端版本详情加载失败。");
  return unwrap(r.data, r.response.status);
}

export async function verifyRelease(releaseId: string): Promise<void> {
  const r = await api.POST("/api/admin/v1/client-releases/{releaseId}/verify", {
    params: { path: { releaseId } },
  });
  requireOk(r.response.status, "客户端包验证失败。");
}

export async function publishRelease(releaseId: string): Promise<void> {
  const r = await api.POST("/api/admin/v1/client-releases/{releaseId}/publish", { params: { path: { releaseId } } });
  requireOk(r.response.status, "客户端版本发布失败。");
}

export async function pauseRelease(releaseId: string): Promise<void> {
  const r = await api.POST("/api/admin/v1/client-releases/{releaseId}/pause", {
    params: { path: { releaseId } },
  });
  requireOk(r.response.status, "客户端版本暂停失败。");
}
