import type { PageKey } from "@/config/navigation";
import type { ResourceDefinition } from "../display";
import { dataDefinitions } from "./data";
import { billingDefinitions } from "./billing";
import { aiDefinitions } from "./ai";
import { productCoreDefinitions } from "./product-core";
import { productConfigDefinitions } from "./product-config";
import { systemDefinitions } from "./system";
import { attachActions } from "./actions";

const definitions = [...dataDefinitions, ...billingDefinitions, ...aiDefinitions, ...productCoreDefinitions, ...productConfigDefinitions, ...systemDefinitions].map(attachActions);

export const resourceDefinitions = Object.fromEntries(definitions.map((definition) => [definition.key, definition])) as Partial<Record<PageKey, ResourceDefinition>>;
