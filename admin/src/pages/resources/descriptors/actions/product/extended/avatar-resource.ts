import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../../display";
import { booleanValue, ensureAction, numberValue, optional, required, requireRow } from "../../core/shared";
import type { PageActionMap } from "../../core/types";

type UpdateRequest = components["schemas"]["com.dongclaw.backend.module.avatar.model.request.admin.AvatarResourceUpdateRequest"];

function downloadBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = filename;
  link.click();
  window.setTimeout(() => URL.revokeObjectURL(url), 30_000);
}

const downloadContent: ResourceAction = {
    key: "download-library-content",
    label: "下载原图核验",
    description: "通过携带管理员认证的二进制接口读取原图，用于真实预览或人工审核。",
    recovery: "该操作只读取原始图片，不改变头像或审核状态。",
    tone: "primary",
    fields: [],
    async execute(_values, row) {
      const id = requireRow(row).id;
      const result = await api.GET("/api/admin/v1/avatar-library/{avatarId}/content", { params: { path: { avatarId: id } }, parseAs: "blob" });
      if (!result.response.ok) throw new Error("头像原图读取失败。");
      const content: unknown = result.data;
      if (!(content instanceof Blob)) throw new Error("后端没有返回可下载的头像二进制内容。");
      downloadBlob(content, `dongclaw-avatar-${id}`);
    },
};

const updateAvatar: ResourceAction = {
  key: "update-avatar-resource",
  label: "编辑头像资源",
  description: "修改头像标签、展示顺序或启用状态，系统会自动使用最新资源版本防止并发覆盖。",
  recovery: "版本冲突时不会覆盖最新数据；刷新列表后重新确认。停用可再次编辑恢复。",
  tone: "warning",
  fields: [
    { key: "label", label: "头像标签", placeholder: "运营可识别名称", required: true },
    { key: "sortOrder", label: "展示顺序", placeholder: "例如 10", type: "number" },
    { key: "enabled", label: "启用头像", placeholder: "", type: "switch" },
  ],
  visible: (row) => row.status !== "DELETED",
  async initialValues(row) {
    const data = requireRow(row).actionData;
    if (!data) throw new Error("当前头像缺少编辑字段，请刷新后重试。");
    return new Map(data);
  },
  async execute(values, row) {
    const avatarId = requireRow(row).id;
    const sortRaw = optional(values, "sortOrder");
    const body = {
      label: required(values, "label", "头像标签"),
      sortOrder: sortRaw === undefined ? undefined : numberValue(values, "sortOrder", "展示顺序"),
      enabled: booleanValue(values, "enabled"),
      version: required(values, "version", "资源版本"),
    } satisfies UpdateRequest;
    ensureAction(await api.PATCH("/api/admin/v1/avatar-library/{avatarId}", { params: { path: { avatarId } }, body }), "头像资源更新失败。");
  },
};

const deleteAvatar: ResourceAction = {
  key: "delete-avatar-resource",
  label: "删除头像资源",
  description: "删除头像后客户端不再获取该资源；已使用资源的回退行为由后端清单规则处理。",
  recovery: "删除接口不提供恢复；如需重新使用必须重新上传并产生新的资源版本。",
  tone: "danger",
  fields: [],
  visible: (row) => row.status !== "DELETED",
  confirmationText: (row) => row?.cells[0],
  async execute(_values, row) {
    const avatarId = requireRow(row).id;
    ensureAction(await api.DELETE("/api/admin/v1/avatar-library/{avatarId}", { params: { path: { avatarId } } }), "头像资源删除失败。");
  },
};

export const avatarResourceActionMap: PageActionMap = {
  avatars: {
    library: { rowActions: [downloadContent, updateAvatar, deleteAvatar] },
  },
};
