import { contextBridge, ipcRenderer } from 'electron'
import type { PortableAuthorizationStatus } from './self-check/types'
import type { ClearPortableTemporaryResult, PortableStorageBreakdown, PortableTemporaryStorage } from './portable-storage'
import type {
  PortableMessageAttachment,
  PortableSessionMaterial,
  PortableSessionMaterialContent,
} from './session-materials'
import type { ClientLogEntry } from '../shared/client-log'
import type {
  PortableArtifactRequest,
  PortableMediaImportRequest,
  PortableVideoProductionRequest,
  PortableResultFile,
  PortableResultPage,
  PortableResultPreview,
  PortableResultQuery,
} from './results/types'

export type { PortableAuthorizationStatus } from './self-check/types'

/**
 * 渲染进程可见的桌面能力。
 *
 * 只暴露必要的读能力与打开目录能力，不暴露任意文件系统访问。
 * 设备标识由主进程读取真实硬件信息；读不到时返回 null，
 * 渲染进程据此禁用绑定按钮，而不是用假指纹提交。
 */
/** 本地自检项，键名与后端 BootSelfCheckModels.ItemKey 中的本地项目一致。 */
export type LocalSelfCheckKey =
  | 'DEVICE_AUTHORIZATION'
  | 'PORTABLE_ROOT'
  | 'WORKSPACE_WRITABLE'
  | 'RESULT_STORAGE'
  | 'FREE_SPACE'
  | 'CLIENT_COMPONENTS'
  | 'FILE_INTEGRITY'
  | 'PYTHON_RUNTIME'
  | 'RIPGREP'
  | 'OFFICE_PYTHON_PACKAGES'
  | 'MEDIA_TOOLS'
  | 'TOOL_INTEGRITY'

export interface LocalSelfCheckResult {
  readonly key: LocalSelfCheckKey
  readonly state: 'PASSED' | 'WARNING' | 'FAILED' | 'SKIPPED'
  readonly technicalDetail: string | null
}

export interface WorkspaceSelection {
  readonly token: string
  readonly path: string
  readonly name: string
}

export interface SessionWorkspace {
  readonly sessionId: string
  readonly path: string
  readonly name: string
}

export interface WorkspaceSearchMatch {
  readonly path: string
  readonly line: number
  readonly column: number
  readonly text: string
}

export interface ReadOnlyDirectoryEntry {
  readonly name: string
  readonly type: 'DIRECTORY' | 'FILE' | 'SYMBOLIC_LINK' | 'OTHER'
  readonly fullPath: string
  readonly sizeBytes: number | null
  readonly modifiedAt: string
}

export interface WorkspaceProcessResult {
  readonly exitCode: number
  readonly stdout: string
  readonly stderr: string
}

export interface DongclawDesktopApi {
  readonly platform: NodeJS.Platform
  readonly versions: Readonly<{
    readonly chrome: string
    readonly electron: string
    readonly node: string
  }>
  /** 授权、运行目录、可用空间、组件与 U 盘工具的真实本地检测。 */
  runLocalSelfCheck(): Promise<readonly LocalSelfCheckResult[]>
  /** 客户端版本号，用于 X-Client-Version 请求头。 */
  readAppVersion(): Promise<string>
  /** 授权 U 盘的硬件指纹。未插入或读取失败时为 null。 */
  readDeviceFingerprint(): Promise<string | null>
  /** 当前运行盘的 license.key 授权状态，与登录账号无关。 */
  readPortableAuthorization(): Promise<PortableAuthorizationStatus>
  readPortableStorage(): Promise<PortableStorageBreakdown>
  readPortableTemporaryStorage(): Promise<PortableTemporaryStorage>
  clearPortableTemporaryStorage(): Promise<ClearPortableTemporaryResult>
  listSessionMaterials(sessionId: string): Promise<readonly PortableSessionMaterial[]>
  storeSessionMaterial(sessionId: string, fileName: string, bytes: Uint8Array): Promise<PortableSessionMaterial>
  readSessionMaterial(sessionId: string, materialId: string): Promise<PortableSessionMaterialContent>
  removeSessionMaterial(sessionId: string, materialId: string): Promise<void>
  listMessageAttachments(sessionId: string): Promise<readonly PortableMessageAttachment[]>
  bindSessionMaterials(sessionId: string, messageId: string, materialIds: readonly string[]): Promise<void>
  portableMaterialContentUrl(sessionId: string, materialId: string): string
  createPortableArtifact(request: PortableArtifactRequest): Promise<PortableResultFile>
  importGeneratedMedia(request: PortableMediaImportRequest): Promise<PortableResultFile>
  producePortableVideo(request: PortableVideoProductionRequest): Promise<PortableResultFile>
  listPortableResults(query: PortableResultQuery): Promise<PortableResultPage>
  readPortableResult(fileId: string): Promise<PortableResultFile>
  previewPortableResult(fileId: string): Promise<PortableResultPreview>
  portableResultContentUrl(fileId: string): string
  referencePortableResult(fileId: string, targetSessionId: string): Promise<PortableSessionMaterial>
  removePortableResult(fileId: string): Promise<void>
  exportSessionMarkdown(sessionId: string, title: string, markdown: string): Promise<string>
  setLaunchOnSystemStartup(enabled: boolean): Promise<boolean>
  setInterfaceScale(scale: 'SMALL' | 'MEDIUM' | 'LARGE'): Promise<void>
  selectWorkspaceDirectory(): Promise<WorkspaceSelection | null>
  bindSessionWorkspace(sessionId: string, selectionToken: string | null): Promise<SessionWorkspace | null>
  readSessionWorkspace(sessionId: string): Promise<SessionWorkspace | null>
  listWorkspaceDirectory(sessionId: string, path: string): Promise<readonly ReadOnlyDirectoryEntry[]>
  readWorkspaceText(sessionId: string, path: string): Promise<string>
  writeWorkspaceText(sessionId: string, relativePath: string, content: string): Promise<void>
  searchWorkspace(sessionId: string, path: string, pattern: string): Promise<readonly WorkspaceSearchMatch[]>
  runWorkspacePython(sessionId: string, scriptRelativePath: string, arguments_: readonly string[]): Promise<WorkspaceProcessResult>
  /** 写入 U 盘内的脱敏客户端业务日志。 */
  writeClientLog(entry: ClientLogEntry): Promise<void>
  /** 当前是否有写入 U 盘的操作在进行，用于状态条与安全退出判定。 */
  readWriteState(): Promise<'idle' | 'writing'>
  /** 在系统文件管理器中打开成果所在目录。 */
  revealPath(path: string): Promise<void>
  /** 退出应用。安全退出的前置检查由服务端 precheck 决定，这里只负责执行。 */
  quitApplication(): Promise<void>
}

const desktopApi: DongclawDesktopApi = {
  platform: process.platform,
  versions: {
    chrome: process.versions.chrome,
    electron: process.versions.electron,
    node: process.versions.node,
  },
  runLocalSelfCheck: () => ipcRenderer.invoke('dongclaw:self-check') as Promise<readonly LocalSelfCheckResult[]>,
  readAppVersion: () => ipcRenderer.invoke('dongclaw:app-version') as Promise<string>,
  readDeviceFingerprint: () => ipcRenderer.invoke('dongclaw:device-fingerprint') as Promise<string | null>,
  readPortableAuthorization: () => ipcRenderer.invoke('dongclaw:portable-authorization') as Promise<PortableAuthorizationStatus>,
  readPortableStorage: () => ipcRenderer.invoke('dongclaw:portable-storage') as Promise<PortableStorageBreakdown>,
  readPortableTemporaryStorage: () => ipcRenderer.invoke('dongclaw:portable-temporary-storage') as Promise<PortableTemporaryStorage>,
  clearPortableTemporaryStorage: () => ipcRenderer.invoke('dongclaw:clear-portable-temporary-storage') as Promise<ClearPortableTemporaryResult>,
  listSessionMaterials: (sessionId) => ipcRenderer.invoke('dongclaw:list-session-materials', sessionId) as Promise<readonly PortableSessionMaterial[]>,
  storeSessionMaterial: (sessionId, fileName, bytes) => ipcRenderer.invoke('dongclaw:store-session-material', sessionId, fileName, bytes) as Promise<PortableSessionMaterial>,
  readSessionMaterial: (sessionId, materialId) => ipcRenderer.invoke('dongclaw:read-session-material', sessionId, materialId) as Promise<PortableSessionMaterialContent>,
  removeSessionMaterial: (sessionId, materialId) => ipcRenderer.invoke('dongclaw:remove-session-material', sessionId, materialId) as Promise<void>,
  listMessageAttachments: (sessionId) => ipcRenderer.invoke('dongclaw:list-message-attachments', sessionId) as Promise<readonly PortableMessageAttachment[]>,
  bindSessionMaterials: (sessionId, messageId, materialIds) => ipcRenderer.invoke('dongclaw:bind-session-materials', sessionId, messageId, [...materialIds]) as Promise<void>,
  portableMaterialContentUrl: (sessionId, materialId) => `dongclaw-material://content/${encodeURIComponent(sessionId)}/${encodeURIComponent(materialId)}`,
  createPortableArtifact: (request) => ipcRenderer.invoke('dongclaw:create-artifact', request) as Promise<PortableResultFile>,
  importGeneratedMedia: (request) => ipcRenderer.invoke('dongclaw:import-generated-media', request) as Promise<PortableResultFile>,
  producePortableVideo: (request) => ipcRenderer.invoke('dongclaw:produce-video', request) as Promise<PortableResultFile>,
  listPortableResults: (query) => ipcRenderer.invoke('dongclaw:list-results', query) as Promise<PortableResultPage>,
  readPortableResult: (fileId) => ipcRenderer.invoke('dongclaw:read-result', fileId) as Promise<PortableResultFile>,
  previewPortableResult: (fileId) => ipcRenderer.invoke('dongclaw:preview-result', fileId) as Promise<PortableResultPreview>,
  portableResultContentUrl: (fileId) => `dongclaw-result://content/${encodeURIComponent(fileId)}`,
  referencePortableResult: (fileId, targetSessionId) => ipcRenderer.invoke('dongclaw:reference-result', fileId, targetSessionId) as Promise<PortableSessionMaterial>,
  removePortableResult: (fileId) => ipcRenderer.invoke('dongclaw:remove-result', fileId) as Promise<void>,
  exportSessionMarkdown: (sessionId, title, markdown) =>
    ipcRenderer.invoke('dongclaw:export-session-markdown', sessionId, title, markdown) as Promise<string>,
  setLaunchOnSystemStartup: (enabled) => ipcRenderer.invoke('dongclaw:set-launch-on-startup', enabled) as Promise<boolean>,
  setInterfaceScale: (scale) => ipcRenderer.invoke('dongclaw:set-interface-scale', scale) as Promise<void>,
  selectWorkspaceDirectory: () => ipcRenderer.invoke('dongclaw:select-workspace') as Promise<WorkspaceSelection | null>,
  bindSessionWorkspace: (sessionId, selectionToken) =>
    ipcRenderer.invoke('dongclaw:bind-session-workspace', sessionId, selectionToken) as Promise<SessionWorkspace | null>,
  readSessionWorkspace: (sessionId) => ipcRenderer.invoke('dongclaw:session-workspace', sessionId) as Promise<SessionWorkspace | null>,
  listWorkspaceDirectory: (sessionId, path) => ipcRenderer.invoke('dongclaw:workspace-list', sessionId, path) as Promise<readonly ReadOnlyDirectoryEntry[]>,
  readWorkspaceText: (sessionId, path) => ipcRenderer.invoke('dongclaw:workspace-read', sessionId, path) as Promise<string>,
  writeWorkspaceText: (sessionId, relativePath, content) => ipcRenderer.invoke('dongclaw:workspace-write', sessionId, relativePath, content) as Promise<void>,
  searchWorkspace: (sessionId, path, pattern) => ipcRenderer.invoke('dongclaw:workspace-search', sessionId, path, pattern) as Promise<readonly WorkspaceSearchMatch[]>,
  runWorkspacePython: (sessionId, scriptRelativePath, arguments_) =>
    ipcRenderer.invoke('dongclaw:workspace-python', sessionId, scriptRelativePath, [...arguments_]) as Promise<WorkspaceProcessResult>,
  writeClientLog: (entry) => ipcRenderer.invoke('dongclaw:client-log', entry) as Promise<void>,
  readWriteState: () => ipcRenderer.invoke('dongclaw:write-state') as Promise<'idle' | 'writing'>,
  revealPath: (path: string) => ipcRenderer.invoke('dongclaw:reveal-path', path) as Promise<void>,
  quitApplication: () => ipcRenderer.invoke('dongclaw:quit') as Promise<void>,
}

contextBridge.exposeInMainWorld('dongclawDesktop', desktopApi)
