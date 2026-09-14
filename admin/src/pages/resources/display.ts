import type { PageKey } from "@/config/navigation";

export type DisplayTone = "success" | "warning" | "danger" | "info" | "neutral";

export interface DisplayRow {
  readonly id: string;
  readonly cells: readonly string[];
  readonly avatar?: {
    readonly src: string;
    readonly alt: string;
  };
  readonly status?: string;
  readonly statusTone?: DisplayTone;
  readonly detailPath?: string;
  readonly actionData?: ReadonlyMap<string, string>;
}

export interface DisplayPage {
  readonly rows: readonly DisplayRow[];
  readonly pageNo: number;
  readonly pageSize: number;
  readonly total: number;
  readonly totalPages: number;
}

export interface LoadParameters {
  readonly pageNo: number;
  readonly pageSize: number;
  readonly keyword?: string;
  readonly status?: string;
}

export interface ResourceActionField {
  readonly key: string;
  readonly label: string;
  readonly placeholder: string;
  readonly type?: "text" | "textarea" | "number" | "password" | "date" | "select" | "switch" | "file";
  readonly required?: boolean;
  readonly options?: readonly ResourceActionOption[];
  readonly loadOptions?: () => Promise<readonly ResourceActionOption[]>;
  readonly multiple?: boolean;
  readonly help?: string;
  readonly accept?: string;
  readonly emptyText?: string;
  readonly repeatable?: boolean;
  readonly minFiles?: number;
  readonly maxFiles?: number;
  readonly readonly?: boolean;
}

export interface ResourceActionOption {
  readonly label: string;
  readonly value: string;
  readonly description?: string;
}

export interface ResourceAction {
  readonly key: string;
  readonly label: string;
  readonly description: string;
  readonly recovery: string;
  readonly tone: "primary" | "warning" | "danger";
  readonly fields: readonly ResourceActionField[];
  readonly visible?: (row: DisplayRow) => boolean;
  readonly confirmationText?: (row?: DisplayRow) => string | undefined;
  readonly initialValues?: (row?: DisplayRow) => Promise<ReadonlyMap<string, string>>;
  readonly execute: (values: ReadonlyMap<string, string>, row?: DisplayRow, files?: ReadonlyMap<string, File>) => Promise<void>;
}

export interface ResourceView {
  readonly key: string;
  readonly label: string;
  readonly columns: readonly string[];
  readonly keywordPlaceholder?: string;
  readonly emptyTitle?: string;
  readonly emptyDescription?: string;
  readonly statusOptions?: readonly {
    readonly label: string;
    readonly value: string;
  }[];
  readonly load: (parameters: LoadParameters) => Promise<DisplayPage>;
  readonly actions?: readonly ResourceAction[];
  readonly rowActions?: readonly ResourceAction[];
}

export interface ResourceDefinition {
  readonly key: PageKey;
  readonly title: string;
  readonly description: string;
  readonly notice?: string;
  readonly primaryAction?: string;
  readonly views: readonly ResourceView[];
}

export interface PageLike<T> {
  readonly items?: readonly T[];
  readonly pageNo?: number;
  readonly pageSize?: number;
  readonly total?: string;
  readonly totalPages?: number;
}

export function mapPage<T>(page: PageLike<T>, mapper: (item: T) => DisplayRow): DisplayPage {
  return {
    rows: (page.items ?? []).map(mapper),
    pageNo: page.pageNo ?? 1,
    pageSize: page.pageSize ?? 20,
    total: Number(page.total ?? 0),
    totalPages: page.totalPages ?? 0,
  };
}

export function mapItems<T>(items: readonly T[], mapper: (item: T) => DisplayRow): DisplayPage {
  const rows = items.map(mapper);
  return {
    rows,
    pageNo: 1,
    pageSize: rows.length || 20,
    total: rows.length,
    totalPages: rows.length ? 1 : 0,
  };
}

export function toneOf(status?: string): DisplayTone {
  if (!status) return "neutral";
  if (/ACTIVE|UP|SUCCESS|SUCCEEDED|PUBLISHED|CREDITED|PAID|RESOLVED|BOUND|ENABLED|VALID/.test(status)) return "success";
  if (/FAILED|DOWN|ERROR|FROZEN|REJECTED|REMOVED|CLOSED|EXPIRED|INVALID/.test(status)) return "danger";
  if (/PENDING|PROCESSING|RUNNING|DRAFT|WARNING|DEGRADED|REVIEW|REFUNDING/.test(status)) return "warning";
  return "info";
}
