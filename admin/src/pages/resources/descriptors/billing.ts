import type { ResourceDefinition } from "../display";
import { accountDefinitions } from "./billing/accounts";
import { commerceDefinitions } from "./billing/commerce";
import { paymentDefinitions } from "./billing/payments";

export const billingDefinitions: readonly ResourceDefinition[] = [...accountDefinitions, ...commerceDefinitions, ...paymentDefinitions];
