import type { ResourceDefinition } from "../display";
import { aiServiceDefinitions } from "./product/ai-services";
import { channelDefinitions } from "./product/channels";
import { deliveryDefinitions } from "./product/delivery";

export const productConfigDefinitions: readonly ResourceDefinition[] = [...aiServiceDefinitions, ...channelDefinitions, ...deliveryDefinitions];
