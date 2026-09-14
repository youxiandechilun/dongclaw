import { api } from "@/api/core/http";
import { unwrap } from "@/api/core/errors";
import type { components } from "@/api/generated/schema";

type S = components["schemas"];
export type AiProviderDefinition = S["com.dongclaw.backend.module.ai.integration.model.AiProviderDefinitionResponse"];
export type AiIntegrationSummary = S["com.dongclaw.backend.module.ai.integration.model.AiIntegrationSummaryResponse"];
export type AiIntegrationResult = S["com.dongclaw.backend.module.ai.integration.model.AiIntegrationResultResponse"];
export type AiIntegrationCreateInput = S["com.dongclaw.backend.module.ai.integration.model.AiIntegrationCreateRequest"];

export async function listAiProviders(): Promise<readonly AiProviderDefinition[]> {
  const result = await api.GET("/api/admin/v1/ai-integrations/providers");
  return unwrap(result.data, result.response.status);
}

export async function listAiIntegrations(): Promise<readonly AiIntegrationSummary[]> {
  const result = await api.GET("/api/admin/v1/ai-integrations");
  return unwrap(result.data, result.response.status);
}

export async function createAiIntegration(input: AiIntegrationCreateInput): Promise<AiIntegrationResult> {
  const result = await api.POST("/api/admin/v1/ai-integrations", { body: input });
  return unwrap(result.data, result.response.status);
}

export async function synchronizeAiIntegration(integrationId: string): Promise<AiIntegrationResult> {
  const result = await api.POST("/api/admin/v1/ai-integrations/{integrationId}/synchronize", {
    params: { path: { integrationId } },
  });
  return unwrap(result.data, result.response.status);
}
