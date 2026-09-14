/*
 * 展示层格式化。
 *
 * 全部输入都是后端下发的字符串数值，禁止用 Number 转换业务 ID。
 * 数据缺失时统一返回占位符，不返回 0、空数组或任何看似成功的值。
 */

/** 数据缺失占位。请求失败与「后端返回 null」都用它，不用 0 冒充。 */
export const PLACEHOLDER = '—'

/** 积分与长整数：字符串分组显示，不做数值运算。 */
export function formatInteger(value: string | null | undefined): string {
  if (value === null || value === undefined || value === '') return PLACEHOLDER
  const negative = value.startsWith('-')
  const digits = negative ? value.slice(1) : value
  if (!/^\d+$/.test(digits)) return value
  const grouped = digits.replace(/\B(?=(\d{3})+(?!\d))/g, ',')
  return negative ? `-${grouped}` : grouped
}

/** 带符号积分变动，用于流水表。 */
export function formatSignedPoints(value: string | null | undefined): string {
  if (value === null || value === undefined || value === '') return PLACEHOLDER
  if (value.startsWith('-')) return formatInteger(value)
  return `+${formatInteger(value)}`
}

/** 人民币整数分转元。仅做字符串拆分，避免浮点误差。 */
export function formatMoneyFen(fen: string | null | undefined): string {
  if (fen === null || fen === undefined || fen === '') return PLACEHOLDER
  const negative = fen.startsWith('-')
  const digits = negative ? fen.slice(1) : fen
  if (!/^\d+$/.test(digits)) return fen
  const padded = digits.padStart(3, '0')
  const yuan = padded.slice(0, -2)
  const cents = padded.slice(-2)
  return `${negative ? '-' : ''}¥${formatInteger(yuan)}.${cents}`
}

const BYTE_UNITS = ['B', 'KB', 'MB', 'GB', 'TB'] as const

/** 字节数。入参是后端字符串，超出安全整数范围时退化为原样显示。 */
export function formatBytes(bytes: string | null | undefined): string {
  if (bytes === null || bytes === undefined || bytes === '') return PLACEHOLDER
  if (!/^\d+$/.test(bytes)) return bytes
  const numeric = Number(bytes)
  if (!Number.isSafeInteger(numeric)) return `${formatInteger(bytes)} B`
  let size = numeric
  let unitIndex = 0
  while (size >= 1024 && unitIndex < BYTE_UNITS.length - 1) {
    size /= 1024
    unitIndex += 1
  }
  const rounded = unitIndex === 0 ? String(size) : size.toFixed(size >= 100 ? 0 : 1)
  return `${rounded} ${BYTE_UNITS[unitIndex]}`
}

/** 比率字符串转百分比展示。 */
export function formatRate(rate: string | null | undefined): string {
  if (rate === null || rate === undefined || rate === '') return PLACEHOLDER
  const numeric = Number(rate)
  if (!Number.isFinite(numeric)) return rate
  return `${(numeric * 100).toFixed(2)}%`
}

function toDate(value: string | null | undefined): Date | null {
  if (!value) return null
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? null : date
}

const pad = (value: number): string => String(value).padStart(2, '0')

/** 日期时间。后端返回带时区偏移的 ISO 8601，这里按本地时区展示。 */
export function formatDateTime(value: string | null | undefined): string {
  const date = toDate(value)
  if (!date) return PLACEHOLDER
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(
    date.getMinutes(),
  )}`
}

export function formatDate(value: string | null | undefined): string {
  const date = toDate(value)
  if (!date) return PLACEHOLDER
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

export function formatTime(value: string | null | undefined): string {
  const date = toDate(value)
  if (!date) return PLACEHOLDER
  return `${pad(date.getHours())}:${pad(date.getMinutes())}`
}

/** 相对时间，用于会话列表与通知。 */
export function formatRelativeTime(value: string | null | undefined): string {
  const date = toDate(value)
  if (!date) return PLACEHOLDER
  const diffMs = Date.now() - date.getTime()
  if (diffMs < 0) return formatDateTime(value)
  const minutes = Math.floor(diffMs / 60_000)
  if (minutes < 1) return '刚刚'
  if (minutes < 60) return `${minutes} 分钟前`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours} 小时前`
  const days = Math.floor(hours / 24)
  if (days < 7) return `${days} 天前`
  return formatDate(value)
}

/** 倒计时秒数转 mm:ss。 */
export function formatCountdown(seconds: number | null): string {
  if (seconds === null || seconds < 0) return PLACEHOLDER
  return `${pad(Math.floor(seconds / 60))}:${pad(seconds % 60)}`
}

/** 视频时长。 */
export function formatDuration(seconds: number | null | undefined): string {
  if (seconds === null || seconds === undefined || seconds < 0) return PLACEHOLDER
  const hours = Math.floor(seconds / 3600)
  const minutes = Math.floor((seconds % 3600) / 60)
  const rest = Math.floor(seconds % 60)
  return hours > 0 ? `${hours}:${pad(minutes)}:${pad(rest)}` : `${minutes}:${pad(rest)}`
}
