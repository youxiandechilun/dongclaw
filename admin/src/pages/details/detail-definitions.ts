import type { DetailDefinition, DetailKey } from "./detail-types";
import { loadUser } from "./definitions/user";
import { loadOrder, loadTask } from "./definitions/transactions";
import { loadRelease, loadSkill } from "./definitions/product";
import { loadException } from "./definitions/exception";
import { loadInvoice, loadPaymentCallback, loadPaymentChannel, loadReconciliation } from "./definitions/billing";
import { loadChatBinding, loadChatTask } from "./definitions/channel";

export const detailDefinitions: Record<DetailKey, DetailDefinition> = {
  user: { key: "user", load: loadUser },
  order: { key: "order", load: loadOrder },
  task: { key: "task", load: loadTask },
  skill: { key: "skill", load: loadSkill },
  release: { key: "release", load: loadRelease },
  exception: { key: "exception", load: loadException },
  "payment-channel": { key: "payment-channel", load: loadPaymentChannel },
  "payment-callback": { key: "payment-callback", load: loadPaymentCallback },
  reconciliation: { key: "reconciliation", load: loadReconciliation },
  invoice: { key: "invoice", load: loadInvoice },
  "chat-binding": { key: "chat-binding", load: loadChatBinding },
  "chat-task": { key: "chat-task", load: loadChatTask },
};
