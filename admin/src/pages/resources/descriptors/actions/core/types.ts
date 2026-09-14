import type { ResourceAction } from "../../../display";

export interface ViewActions {
  readonly actions?: readonly ResourceAction[];
  readonly rowActions?: readonly ResourceAction[];
}

export type PageActionMap = Readonly<Record<string, Readonly<Record<string, ViewActions>>>>;
