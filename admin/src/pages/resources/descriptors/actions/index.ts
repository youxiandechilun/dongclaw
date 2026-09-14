import type { ResourceAction, ResourceDefinition, ResourceView } from "../../display";
import { commerceActionMap } from "./billing/commerce";
import { billingServiceActionMap } from "./billing/services";
import { billingEditActionMap } from "./billing/edit";
import { invoiceConfigurationActionMap } from "./billing/invoice-config";
import { productCoreActionMap } from "./product/core";
import { deliveryActionMap } from "./product/delivery";
import { aiCreateActionMap } from "./product/ai-create";
import { aiLifecycleActionMap } from "./product/ai-lifecycle";
import { aiEditActionMap } from "./product/ai-edit";
import { channelActionMap } from "./product/channels";
import { productEditActionMap } from "./product/edits";
import { uploadActionMap } from "./product/extended/uploads";
import { officialOrderActionMap } from "./product/extended/official-order";
import { avatarResourceActionMap } from "./product/extended/avatar-resource";
import { accessMessagingActionMap } from "./system/access-messaging";
import { securitySettingsActionMap } from "./system/security-settings";
import { authEditActionMap } from "./system/auth-edit";
import { systemEditActionMap } from "./system/config-edit";
import type { PageActionMap, ViewActions } from "./core/types";

const maps: readonly PageActionMap[] = [
  commerceActionMap,
  billingServiceActionMap,
  billingEditActionMap,
  invoiceConfigurationActionMap,
  productCoreActionMap,
  deliveryActionMap,
  aiCreateActionMap,
  aiLifecycleActionMap,
  aiEditActionMap,
  channelActionMap,
  productEditActionMap,
  uploadActionMap,
  officialOrderActionMap,
  avatarResourceActionMap,
  accessMessagingActionMap,
  securitySettingsActionMap,
  authEditActionMap,
  systemEditActionMap,
];

function findActions(pageKey: string, viewKey: string): ViewActions | undefined {
  const actions: ResourceAction[] = [];
  const rowActions: ResourceAction[] = [];
  for (const map of maps) {
    const entry = map[pageKey]?.[viewKey];
    if (entry?.actions) actions.push(...entry.actions);
    if (entry?.rowActions) rowActions.push(...entry.rowActions);
  }
  if (!actions.length && !rowActions.length) return undefined;
  return {
    ...(actions.length ? { actions } : {}),
    ...(rowActions.length ? { rowActions } : {}),
  };
}

export function attachActions(definition: ResourceDefinition): ResourceDefinition {
  const views: readonly ResourceView[] = definition.views.map((view) => {
    const actions = findActions(definition.key, view.key);
    return actions ? { ...view, ...actions } : view;
  });
  return { ...definition, views };
}
