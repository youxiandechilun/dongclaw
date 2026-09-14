import { api } from "@/api/core/http";
import type { ResourceAction } from "../../../../display";
import { ensureAction, optional, required, requireRow } from "../../core/shared";
import type { PageActionMap } from "../../core/types";

function fileBody(file: File): { file: string } {
  return { file: file.name };
}

const uploadAvatar: ResourceAction = {
  key: "upload-avatar",
  label: "上传头像",
  description: "向平台头像库上传真实图片资源，并设置可读标签和展示顺序。",
  recovery: "上传资源可以在未被引用时删除；失败时不会创建假资源。",
  tone: "primary",
  fields: [
    { key: "file", label: "头像文件", placeholder: "选择图片", type: "file", required: true, accept: "image/png,image/jpeg" },
    { key: "label", label: "资源标签", placeholder: "可识别名称", required: true },
    { key: "sortOrder", label: "排序", placeholder: "可选", type: "number" },
  ],
  async execute(values, _row, files) {
    const file = files?.get("file");
    if (!file) throw new Error("请选择头像文件。");
    const sortOrderRaw = optional(values, "sortOrder");
    const form = new FormData();
    form.append("file", file, file.name);
    ensureAction(
      await api.POST("/api/admin/v1/avatar-library", {
        params: { query: { label: required(values, "label", "资源标签"), sortOrder: sortOrderRaw ? Number(sortOrderRaw) : undefined } },
        body: fileBody(file),
        bodySerializer: () => form,
      }),
      "头像资源上传失败。",
    );
  },
};

const uploadOfficialAvatar: ResourceAction = {
  key: "upload-official-avatar",
  label: "替换官方头像",
  description: "选择图片替换该官方 dong虾的头像；资源版本由系统自动维护。",
  recovery: "原头像资源和配置历史保留；版本冲突不会覆盖最新配置。",
  tone: "warning",
  fields: [{ key: "file", label: "头像文件", placeholder: "选择图片", type: "file", required: true, accept: "image/png,image/jpeg" }],
  visible: (row) => row.status === "DRAFT",
  initialValues: async (row) => new Map(row?.actionData ?? []),
  async execute(values, row, files) {
    const assistantId = requireRow(row).id;
    const file = files?.get("file");
    if (!file) throw new Error("请选择头像文件。");
    const version = Number(required(values, "version", "当前资源版本"));
    if (!Number.isFinite(version)) throw new Error("当前资源版本无效，请刷新后重试。");
    const form = new FormData();
    form.append("file", file, file.name);
    ensureAction(
      await api.POST("/api/admin/v1/official-assistants/{assistantId}/avatar", {
        params: { path: { assistantId }, query: { version } },
        body: fileBody(file),
        bodySerializer: () => form,
      }),
      "官方 dong虾头像替换失败。",
    );
  },
};

export const uploadActionMap: PageActionMap = {
  avatars: { library: { actions: [uploadAvatar] } },
  "official-assistants": { assistants: { rowActions: [uploadOfficialAvatar] } },
};
