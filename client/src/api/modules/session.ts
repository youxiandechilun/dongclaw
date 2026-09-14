/* session 域真实接口：会话与消息。 */

import type {
  AssistantSessionGroup,
  ChatSessionSummary,
  ChatMessage,
  CreateSessionRequest,
  MessagePage,
  MessagePageQuery,
  RenameSessionRequest,
  SendMessageRequest,
  SendMessageResult,
  SessionOpening,
  SessionSearchResult,
  SessionContextStatus,
} from '../contract/session'
import { sessionEndpoints } from '../endpoints'
import { request } from '../core/http'
import { ClientApiError } from '../core/errors'

/** 助手树第二级。按 assistantId 分组返回，最近会话跨助手单独取。 */
export const getSessionGroups = (): Promise<readonly AssistantSessionGroup[]> =>
  request<readonly AssistantSessionGroup[]>(sessionEndpoints.list, { query: { grouped: true } })

export const getRecentSessions = (limit: number): Promise<readonly ChatSessionSummary[]> =>
  request<readonly ChatSessionSummary[]>(sessionEndpoints.list, { query: { scope: 'RECENT', limit } })

export const getSessionsByAssistant = (assistantId: string): Promise<readonly ChatSessionSummary[]> =>
  request<readonly ChatSessionSummary[]>(sessionEndpoints.list, { query: { assistantId } })

export const getSession = (sessionId: string): Promise<ChatSessionSummary> =>
  request<ChatSessionSummary>(sessionEndpoints.detail(sessionId))

export const createSession = (body: CreateSessionRequest): Promise<ChatSessionSummary> =>
  request<ChatSessionSummary, CreateSessionRequest>(sessionEndpoints.create, { method: 'POST', body })

export const renameSession = (body: RenameSessionRequest): Promise<ChatSessionSummary> =>
  request<ChatSessionSummary, RenameSessionRequest>(sessionEndpoints.rename(body.sessionId), {
    method: 'PATCH',
    body,
  })

export const deleteSession = (sessionId: string): Promise<void> =>
  request<void>(sessionEndpoints.remove(sessionId), { method: 'DELETE' })

export const pinSession = (sessionId: string, pinned: boolean): Promise<ChatSessionSummary> =>
  request<ChatSessionSummary, { readonly pinned: boolean }>(sessionEndpoints.pin(sessionId), {
    method: 'PATCH',
    body: { pinned },
  })

function exportDesktop() {
  const desktop = window.dongclawDesktop
  if (desktop) return desktop
  throw new ClientApiError({
    message: '当前不是 dongclaw Windows 客户端，无法把会话写入 U 盘。',
    status: 0,
    code: 'CLIENT_DESKTOP_BRIDGE_UNAVAILABLE',
  })
}

async function allMessages(sessionId: string): Promise<readonly ChatMessage[]> {
  const pages: ChatMessage[][] = []
  let cursor: string | undefined
  for (let pageNo = 0; pageNo < 10_000; pageNo += 1) {
    const page = await getMessages({ sessionId, beforeMessageId: cursor, pageSize: 100 })
    pages.unshift([...page.items])
    if (!page.hasMore || page.nextCursor === null) return pages.flat()
    cursor = page.nextCursor
  }
  throw new Error('会话消息数量超过导出限制。')
}

function markdown(session: ChatSessionSummary, messages: readonly ChatMessage[]): string {
  const lines = [
    `# ${session.title}`,
    '',
    `- dong虾：${session.assistantName}`,
    `- 导出时间：${new Intl.DateTimeFormat('zh-CN', { dateStyle: 'long', timeStyle: 'medium' }).format(new Date())}`,
    '',
  ]
  for (const message of messages) {
    lines.push(`## ${message.role === 'USER' ? '用户' : session.assistantName}`)
    lines.push('')
    lines.push(message.content || '（正文已按隐私保留规则清除）')
    if (message.attachments.length > 0) {
      lines.push('', ...message.attachments.map((item) => `- 附件：${item.fileName}`))
    }
    lines.push('', `时间：${new Intl.DateTimeFormat('zh-CN', { dateStyle: 'short', timeStyle: 'medium' }).format(new Date(message.createdAt))}`, '')
  }
  return `${lines.join('\n')}\n`
}

export async function exportSession(sessionId: string): Promise<{ readonly localPath: string }> {
  const [session, messages] = await Promise.all([getSession(sessionId), allMessages(sessionId)])
  return {
    localPath: await exportDesktop().exportSessionMarkdown(
      sessionId, session.title, markdown(session, messages),
    ),
  }
}

/** 空会话的问候与建议任务由服务端按助手下发。 */
export const getSessionOpening = (sessionId: string): Promise<SessionOpening> =>
  request<SessionOpening>(sessionEndpoints.opening(sessionId))

export const getMessages = (query: MessagePageQuery): Promise<MessagePage> =>
  request<MessagePage>(sessionEndpoints.messages(query.sessionId), {
    query: { beforeMessageId: query.beforeMessageId, pageSize: query.pageSize },
  }).then(async (page) => {
    const desktop = window.dongclawDesktop
    if (!desktop) return page
    const local = await desktop.listMessageAttachments(query.sessionId)
    const grouped = new Map<string, typeof local>()
    for (const attachment of local) {
      grouped.set(attachment.messageId, [
        ...(grouped.get(attachment.messageId) ?? []), attachment,
      ])
    }
    return {
      ...page,
      items: page.items.map((message) => {
        const additions = (grouped.get(message.messageId) ?? [])
          .filter((item) => !message.attachments.some(
            (existing) => existing.attachmentId === item.attachmentId,
          ))
          .map((item) => ({
            attachmentId: item.attachmentId,
            fileName: item.fileName,
            fileType: item.fileType,
            sizeBytes: item.sizeBytes,
            thumbnailUrl: item.fileKind === 'IMAGE'
              ? desktop.portableMaterialContentUrl(query.sessionId, item.attachmentId)
              : null,
          }))
        return additions.length === 0
          ? message
          : { ...message, attachments: [...message.attachments, ...additions] }
      }),
    }
  })

export const sendMessage = (body: SendMessageRequest, idempotencyKey: string): Promise<SendMessageResult> =>
  request<SendMessageResult, SendMessageRequest>(sessionEndpoints.sendMessage(body.sessionId), {
    method: 'POST',
    body,
    idempotencyKey,
  })

export const interruptSession = (sessionId: string): Promise<void> =>
  request<void>(sessionEndpoints.interrupt(sessionId), { method: 'POST' })

export const getSessionContext = (sessionId: string): Promise<SessionContextStatus> =>
  request<SessionContextStatus>(sessionEndpoints.context(sessionId))

export const compactSessionContext = (sessionId: string): Promise<SessionContextStatus> =>
  request<SessionContextStatus>(sessionEndpoints.compactContext(sessionId), { method: 'POST' })

/** 同时匹配 dong虾名称与会话名称，两类命中分组返回。 */
export const searchSessions = (keyword: string): Promise<SessionSearchResult> =>
  request<SessionSearchResult>(sessionEndpoints.search, { query: { keyword } })
