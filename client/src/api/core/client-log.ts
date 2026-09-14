import type { ClientLogEntry } from '../../shared/client-log'

/** 日志写入失败不能影响业务请求；这里只发送脱敏结构化字段。 */
export function recordClientEvent(entry: ClientLogEntry): void {
  void window.dongclawDesktop?.writeClientLog(entry).catch(() => undefined)
}
