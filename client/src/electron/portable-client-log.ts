import { appendFile, mkdir } from 'node:fs/promises'
import { dirname, join } from 'node:path'
import type { ClientLogEntry, ClientLogLevel } from '../shared/client-log'
import type { PortableLayout } from './self-check/types'

const LEVELS = new Set<ClientLogLevel>(['INFO', 'WARN', 'ERROR'])
const MAX_TEXT_LENGTH = 256

function optionalText(value: unknown): string | undefined {
  return typeof value === 'string' && value.length <= MAX_TEXT_LENGTH ? value : undefined
}

function optionalNumber(value: unknown): number | undefined {
  return typeof value === 'number' && Number.isFinite(value) && value >= 0 ? value : undefined
}

function parseEntry(value: unknown): ClientLogEntry {
  if (typeof value !== 'object' || value === null) throw new Error('客户端日志事件无效。')
  const candidate = value as Partial<ClientLogEntry>
  if (!candidate.level || !LEVELS.has(candidate.level)) throw new Error('客户端日志级别无效。')
  if (typeof candidate.event !== 'string' || !candidate.event || candidate.event.length > 64) {
    throw new Error('客户端日志事件名称无效。')
  }
  return {
    level: candidate.level,
    event: candidate.event,
    method: optionalText(candidate.method),
    path: optionalText(candidate.path),
    status: optionalNumber(candidate.status),
    code: optionalText(candidate.code),
    requestId: optionalText(candidate.requestId),
    taskId: optionalText(candidate.taskId),
    sessionId: optionalText(candidate.sessionId),
    taskStatus: optionalText(candidate.taskStatus),
    streamRevision: optionalNumber(candidate.streamRevision),
    durationMs: optionalNumber(candidate.durationMs),
  }
}

export class PortableClientLog {
  readonly path: string
  private pending: Promise<void> = Promise.resolve()

  constructor(layout: PortableLayout) {
    this.path = join(layout.data, 'logs', 'client.log')
  }

  write(value: unknown): Promise<void> {
    const entry = parseEntry(value)
    const line = `${JSON.stringify({ timestamp: new Date().toISOString(), ...entry })}\n`
    this.pending = this.pending.then(async () => {
      await mkdir(dirname(this.path), { recursive: true })
      await appendFile(this.path, line, 'utf8')
    })
    return this.pending
  }
}
