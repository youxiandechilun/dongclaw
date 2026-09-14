import type {
  LocalTaskAction,
  LocalTaskActionBatch,
  LocalTaskActionResult,
} from '../../api/contract/task'
import type { ChatSessionSummary } from '../../api/contract/session'
import type { PortableVideoProductionPlan } from '../../electron/results/types'

const MAX_RESULT_OUTPUT_LENGTH = 2_097_152
const MAX_RESULT_ERROR_LENGTH = 500

export interface LocalTaskExecutionContext {
  readonly taskId: string
  readonly session: ChatSessionSummary
}

export async function executeLocalTaskBatch(
  batch: LocalTaskActionBatch,
  context: LocalTaskExecutionContext,
): Promise<readonly LocalTaskActionResult[]> {
  const desktop = window.dongclawDesktop
  if (!desktop) {
    return batch.actions.map((action) => failed(action, '当前环境不是 dongclaw Windows 客户端。'))
  }
  const results: LocalTaskActionResult[] = []
  for (const action of batch.actions) {
    try {
      switch (action.type) {
        case 'LIST_DIRECTORY': {
          if (!action.path) throw new Error('目录读取动作缺少文件夹路径。')
          const entries = await desktop.listWorkspaceDirectory(batch.sessionId, action.path)
          results.push(succeeded(action, 0, JSON.stringify(entries), ''))
          break
        }
        case 'READ_TEXT': {
          if (!action.path) throw new Error('读取动作缺少文件路径。')
          const content = await desktop.readWorkspaceText(batch.sessionId, action.path)
          results.push(succeeded(action, 0, content, ''))
          break
        }
        case 'WRITE_TEXT': {
          results.push(failed(action, '本地文件只允许查看，禁止编辑或覆盖。'))
          break
        }
        case 'SEARCH_TEXT': {
          if (!action.path || !action.pattern) throw new Error('搜索动作缺少路径或搜索内容。')
          const matches = await desktop.searchWorkspace(batch.sessionId, action.path, action.pattern)
          results.push(succeeded(action, 0, JSON.stringify(matches), ''))
          break
        }
        case 'RUN_PYTHON': {
          results.push(failed(action, '本地文件只允许查看，禁止执行脚本。'))
          break
        }
        case 'CREATE_ARTIFACT': {
          if (!action.path || action.content === null) throw new Error('成果创建动作参数不完整。')
          const file = await desktop.createPortableArtifact({
            taskId: context.taskId,
            sessionId: batch.sessionId,
            sessionTitle: context.session.title,
            assistantId: context.session.assistantId,
            assistantKind: context.session.assistantKind,
            assistantName: context.session.assistantName,
            assistantAvatarUrl: context.session.assistantAvatarUrl,
            fileName: action.path,
            content: action.content,
          })
          results.push(succeeded(action, 0, JSON.stringify({
            fileId: file.fileId,
            fileName: file.fileName,
            sizeBytes: file.sizeBytes,
            localPath: file.localPath,
            createdAt: file.createdAt,
          }), ''))
          break
        }
        case 'IMPORT_MEDIA': {
          if (!action.path || action.content === null) throw new Error('媒体成果动作参数不完整。')
          const mediaKind = action.arguments[0]
          if (mediaKind !== 'IMAGE' && mediaKind !== 'VIDEO') throw new Error('媒体成果类型无效。')
          const duration = action.arguments[1] ? Number(action.arguments[1]) : null
          const file = await desktop.importGeneratedMedia({
            taskId: context.taskId,
            sessionId: batch.sessionId,
            sessionTitle: context.session.title,
            assistantId: context.session.assistantId,
            assistantKind: context.session.assistantKind,
            assistantName: context.session.assistantName,
            assistantAvatarUrl: context.session.assistantAvatarUrl,
            fileName: action.path,
            sourceUrl: action.content,
            fileKind: mediaKind,
            durationSeconds: duration,
          })
          results.push(succeeded(action, 0, JSON.stringify({
            fileId: file.fileId,
            fileName: file.fileName,
            sizeBytes: file.sizeBytes,
            localPath: file.localPath,
            durationSeconds: file.durationSeconds,
            createdAt: file.createdAt,
          }), ''))
          break
        }
        case 'PRODUCE_VIDEO': {
          if (!action.path || action.content === null) throw new Error('长视频制作动作参数不完整。')
          const plan = parseVideoPlan(action.content)
          const file = await desktop.producePortableVideo({
            taskId: context.taskId,
            sessionId: batch.sessionId,
            sessionTitle: context.session.title,
            assistantId: context.session.assistantId,
            assistantKind: context.session.assistantKind,
            assistantName: context.session.assistantName,
            assistantAvatarUrl: context.session.assistantAvatarUrl,
            fileName: action.path,
            plan,
          })
          results.push(succeeded(action, 0, JSON.stringify({
            fileId: file.fileId,
            fileName: file.fileName,
            sizeBytes: file.sizeBytes,
            localPath: file.localPath,
            durationSeconds: file.durationSeconds,
            createdAt: file.createdAt,
          }), ''))
          break
        }
      }
    } catch (error) {
      results.push(failed(action, localError(error)))
    }
  }
  return results
}

function parseVideoPlan(content: string): PortableVideoProductionPlan {
  const value: unknown = JSON.parse(content)
  if (typeof value !== 'object' || value === null || Array.isArray(value)) {
    throw new Error('长视频制作计划格式无效。')
  }
  return value as PortableVideoProductionPlan
}

function succeeded(
  action: LocalTaskAction,
  exitCode: number,
  stdout: string,
  stderr: string,
): LocalTaskActionResult {
  return {
    actionId: action.actionId,
    succeeded: true,
    exitCode,
    stdout: limited(stdout, MAX_RESULT_OUTPUT_LENGTH),
    stderr: limited(stderr, MAX_RESULT_OUTPUT_LENGTH),
    errorMessage: null,
  }
}

function failed(action: LocalTaskAction, message: string): LocalTaskActionResult {
  return {
    actionId: action.actionId,
    succeeded: false,
    exitCode: -1,
    stdout: '',
    stderr: '',
    errorMessage: limited(message, MAX_RESULT_ERROR_LENGTH),
  }
}

function limited(value: string, maximum: number): string {
  return value.length <= maximum ? value : value.slice(0, maximum)
}

function localError(error: unknown): string {
  return error instanceof Error && error.message ? error.message : '本地工作区动作执行失败。'
}
