import type { ResourceDefinition } from "../display";
import { accessDefinitions } from "./system/access";
import { messagingDefinitions } from "./system/messaging";
import { securityDefinitions } from "./system/security";
import { operationDefinitions } from "./system/operations";

export const systemDefinitions: readonly ResourceDefinition[] = [...accessDefinitions, ...messagingDefinitions, ...securityDefinitions, ...operationDefinitions];
