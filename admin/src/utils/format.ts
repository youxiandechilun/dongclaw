export function fallback(value: string | number | null | undefined): string {
  if (value === null || value === undefined || value === "") return "暂不可用";
  return String(value);
}

export function formatInteger(value: string | number | null | undefined): string {
  if (value === null || value === undefined || value === "") return "暂不可用";
  const parsed = Number(value);
  return Number.isFinite(parsed) ? new Intl.NumberFormat("zh-CN").format(parsed) : String(value);
}

export function formatFen(value: string | number | null | undefined): string {
  if (value === null || value === undefined || value === "") return "暂不可用";
  const parsed = Number(value);
  if (!Number.isFinite(parsed)) return String(value);
  return new Intl.NumberFormat("zh-CN", {
    style: "currency",
    currency: "CNY",
  }).format(parsed / 100);
}

export function formatDateTime(value: string | null | undefined): string {
  if (!value) return "暂不可用";
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) return value;
  return new Intl.DateTimeFormat("zh-CN", {
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit",
    hour12: false,
  }).format(parsed);
}
