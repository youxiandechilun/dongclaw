import type { AiIntegrationCreateInput } from "@/api/modules/ai-integrations";

type ProviderCode = AiIntegrationCreateInput["providerCode"];
type StatusTagType = "success" | "warning" | "danger" | "info";

export const providerMarks: Readonly<Record<ProviderCode, string>> = {
  VOLCENGINE_ARK: "火",
  DEEPSEEK: "D",
  ZHIPU: "智",
  ALIBABA_BAILIAN: "通",
  OPENAI_COMPATIBLE: "O",
  ANTHROPIC_COMPATIBLE: "A",
};

export function statusType(status?: string): StatusTagType {
  if (status === "ACTIVE") return "success";
  if (status === "ERROR" || status === "DISABLED") return "danger";
  return status === "DRAFT" || status === "VALIDATING" ? "warning" : "info";
}
