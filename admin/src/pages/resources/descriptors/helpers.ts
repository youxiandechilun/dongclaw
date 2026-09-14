import { ApiError, unwrap, type ApiEnvelope } from "@/api/core/errors";
import type { DisplayPage, DisplayRow, PageLike } from "../display";
import { mapItems, mapPage } from "../display";

export interface ApiResult<T> {
  readonly data?: ApiEnvelope<T>;
  readonly error?: ApiEnvelope<never>;
  readonly response: Response;
}

export function dataOf<T>(result: ApiResult<T>, message: string): T {
  if (!result.response.ok) {
    if (result.error?.code) {
      throw new ApiError({
        status: result.response.status,
        code: result.error.code,
        message: result.error.message ?? message,
        requestId: result.error.requestId,
        fields: result.error.errors,
      });
    }
    throw new ApiError({
      status: result.response.status,
      code: "RESOURCE_LOAD_FAILED",
      message,
    });
  }
  return unwrap(result.data, result.response.status);
}

export function optionalDataOf<T>(result: ApiResult<T>, message: string, missingCodes: readonly string[]): T | undefined {
  if (!result.response.ok && result.error?.code && missingCodes.includes(result.error.code)) return undefined;
  return dataOf(result, message);
}

export function pageOf<T>(result: ApiResult<PageLike<T>>, message: string, mapper: (item: T) => DisplayRow): DisplayPage {
  return mapPage(dataOf(result, message), mapper);
}

export function itemsOf<T>(result: ApiResult<readonly T[]>, message: string, mapper: (item: T) => DisplayRow): DisplayPage {
  return mapItems(dataOf(result, message), mapper);
}
