import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import { fallback, formatDateTime, formatInteger } from "@/utils/format";
import type { ResourceView } from "../../display";
import { mapItems, toneOf } from "../../display";
import { optionalDataOf } from "../helpers";

type Manifest = components["schemas"]["com.dongclaw.backend.module.assistant.model.response.manifest.OfficialAssistantManifestResponse"];

export const officialManifestView: ResourceView = {
  key: "manifest",
  label: "客户端配置清单",
  columns: ["清单版本", "操作类型", "助手数量", "发布时间"],
  async load() {
    const result = await api.GET("/api/admin/v1/official-assistants/manifest");
    const item = optionalDataOf(result, "官方 dong虾客户端清单加载失败。", ["ASSISTANT_NOT_FOUND"]);
    if (!item) return mapItems<Manifest>([], () => ({ id: "", cells: [] }));
    return mapItems<Manifest>([item], (value) => ({
      id: fallback(value.manifestId),
      cells: [
        fallback(value.manifestVersion),
        fallback(value.operation),
        formatInteger(value.assistantCount),
        formatDateTime(value.publishedAt),
      ],
      status: fallback(value.status),
      statusTone: toneOf(value.status),
    }));
  },
};
