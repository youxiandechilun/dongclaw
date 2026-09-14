export type ClientLogLevel = 'INFO' | 'WARN' | 'ERROR'

/** 便携客户端脱敏业务日志；不允许写入令牌、消息正文或文件内容。 */
export interface ClientLogEntry {
  readonly level: ClientLogLevel
  readonly event: string
  readonly method?: string
  readonly path?: string
  readonly status?: number
  readonly code?: string
  readonly requestId?: string
  readonly taskId?: string
  readonly sessionId?: string
  readonly taskStatus?: string
  readonly streamRevision?: number
  readonly durationMs?: number
}
