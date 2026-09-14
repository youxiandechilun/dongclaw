import { api } from "@/api/core/http";
import { ensureAction } from "./shared";

export async function uploadManagedImage(file: File, label: string): Promise<string> {
  const form = new FormData();
  form.append("file", file, file.name);
  const uploaded = ensureAction(
    await api.POST("/api/admin/v1/avatar-library", {
      params: { query: { label, sortOrder: 0 } },
      body: { file: file.name },
      bodySerializer: () => form,
    }),
    "图片上传失败。",
  );
  if (!uploaded.avatarId) throw new Error("图片上传结果缺少资源信息。");
  return `/api/public/v1/avatar-resources/${uploaded.avatarId}/content?v=${uploaded.resourceVersion ?? "1"}`;
}
