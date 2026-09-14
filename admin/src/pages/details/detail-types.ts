import type { DisplayTone } from "@/pages/resources/display";

export type DetailKey =
  | "user"
  | "order"
  | "task"
  | "skill"
  | "release"
  | "exception"
  | "payment-channel"
  | "payment-callback"
  | "reconciliation"
  | "invoice"
  | "chat-binding"
  | "chat-task";

export interface DetailPair {
  readonly label: string;
  readonly value: string;
}
export interface DetailSection {
  readonly title: string;
  readonly items: readonly DetailPair[];
}
export interface DetailTableRow {
  readonly id: string;
  readonly cells: readonly string[];
  readonly detailPath?: string;
  readonly actions?: readonly DetailAction[];
}
export interface DetailTable {
  readonly key: string;
  readonly title: string;
  readonly columns: readonly string[];
  readonly rows: readonly DetailTableRow[];
  readonly total: number;
  readonly note?: string;
}
export interface ActionField {
  readonly key: string;
  readonly label: string;
  readonly placeholder: string;
  readonly type?: "text" | "textarea" | "number" | "select";
  readonly required?: boolean;
  readonly options?: readonly { readonly label: string; readonly value: string }[];
}
export interface DetailAction {
  readonly key: string;
  readonly label: string;
  readonly description: string;
  readonly recovery: string;
  readonly tone: "primary" | "warning" | "danger";
  readonly confirmationText?: string;
  readonly fields: readonly ActionField[];
  readonly execute: (values: ReadonlyMap<string, string>) => Promise<string | void>;
}
export interface DetailData {
  readonly id: string;
  readonly title: string;
  readonly description: string;
  readonly status: string;
  readonly statusTone: DisplayTone;
  readonly backPath: string;
  readonly sections: readonly DetailSection[];
  readonly tables?: readonly DetailTable[];
  readonly actions: readonly DetailAction[];
}
export interface DetailDefinition {
  readonly key: DetailKey;
  readonly load: (id: string) => Promise<DetailData>;
}
