import { app, BrowserWindow, ipcMain, Menu, shell } from 'electron'
import { mkdir, writeFile } from 'node:fs/promises'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { runLocalSelfCheck } from './self-check/checks'
import { readPortableDeviceFingerprint, resolvePortableLayout } from './self-check/portable'
import { readPortableAuthorization } from './self-check/authorization'
import { clearPortableTemporaryStorage, readPortableStorage, readPortableTemporaryStorage } from './portable-storage'
import { registerMaterialContentProtocol, registerMaterialSchemePrivileges } from './materials/content-protocol'
import {
  APPLICATION_ENTRY_URL,
  registerApplicationContentProtocol,
  registerApplicationSchemePrivileges,
} from './application/content-protocol'
import { registerMaterialHandlers } from './materials/ipc-handlers'
import { exportSessionMarkdown } from './session-export'
import { WorkspaceRegistry } from './workspace-access'
import { WorkspaceRuntime } from './workspace-runtime'
import { PortableClientLog } from './portable-client-log'
import { PortableResultService } from './results/service'
import { registerResultContentProtocol, registerResultSchemePrivileges } from './results/content-protocol'
import { migratePreviousDeliveryManifest } from './self-check/release-migration'
import type {
  PortableArtifactRequest, PortableMediaImportRequest,
  PortableResultOrigin, PortableResultQuery, PortableVideoProductionPlan,
  PortableVideoProductionRequest,
} from './results/types'

const currentDirectory = dirname(fileURLToPath(import.meta.url))

registerResultSchemePrivileges()
registerMaterialSchemePrivileges()
registerApplicationSchemePrivileges()

const portableLayout = resolvePortableLayout(app)
app.setPath('userData', join(portableLayout.data, 'app-state'))
const workspaceRegistry = new WorkspaceRegistry(join(portableLayout.data, 'session-workspaces.json'))
const workspaceRuntime = new WorkspaceRuntime(portableLayout, () => ({
  desktop: app.getPath('desktop'),
  downloads: app.getPath('downloads'),
  documents: app.getPath('documents'),
}))
const selfCheckLogPath = join(portableLayout.data, 'logs', 'self-check-latest.json')
const clientLog = new PortableClientLog(portableLayout)
const resultService = new PortableResultService(portableLayout)
let releaseMigration: Promise<void> = Promise.resolve()

async function runAndRecordSelfCheck(): Promise<Awaited<ReturnType<typeof runLocalSelfCheck>>> {
  const results = await runLocalSelfCheck(app, portableLayout)
  await mkdir(dirname(selfCheckLogPath), { recursive: true })
  await writeFile(selfCheckLogPath, `${JSON.stringify({
    checkedAt: new Date().toISOString(),
    portableRoot: portableLayout.root,
    results,
  }, null, 2)}\n`, 'utf8')
  return results
}

function beginReleaseMigration(): void {
  releaseMigration = (async () => {
    try {
      const migrated = await migratePreviousDeliveryManifest({
        packaged: app.isPackaged,
        executableFile: process.env.PORTABLE_EXECUTABLE_FILE,
        layout: portableLayout,
      })
      if (migrated) {
        await clientLog.write({ level: 'INFO', event: 'delivery_manifest_migrated' })
      }
    } catch (error) {
      await clientLog.write({
        level: 'WARN',
        event: 'delivery_manifest_migration_failed',
        code: error instanceof Error ? error.message.slice(0, 256) : 'UNKNOWN_MIGRATION_ERROR',
      })
    }
  })()
}

function textArgument(value: unknown, label: string): string {
  if (typeof value !== 'string' || !value.trim()) throw new Error(`${label}无效。`)
  return value
}

function recordArgument(value: unknown, label: string): Readonly<Record<string, unknown>> {
  if (typeof value !== 'object' || value === null || Array.isArray(value)) throw new Error(`${label}无效。`)
  return value as Readonly<Record<string, unknown>>
}

function resultOrigin(source: Readonly<Record<string, unknown>>): PortableResultOrigin {
  const assistantKind = source.assistantKind
  if (assistantKind !== 'OFFICIAL' && assistantKind !== 'CUSTOM') throw new Error('dong虾类型无效。')
  return {
    taskId: textArgument(source.taskId, '任务'), sessionId: textArgument(source.sessionId, '会话'),
    sessionTitle: textArgument(source.sessionTitle, '会话名称'), assistantId: textArgument(source.assistantId, 'dong虾'),
    assistantKind, assistantName: textArgument(source.assistantName, 'dong虾名称'),
    assistantAvatarUrl: typeof source.assistantAvatarUrl === 'string' ? source.assistantAvatarUrl : null,
  }
}

function artifactRequest(value: unknown): PortableArtifactRequest {
  const source = recordArgument(value, '成果请求')
  return {
    ...resultOrigin(source), fileName: textArgument(source.fileName, '成果文件名'),
    content: textArgument(source.content, '成果内容'),
  }
}

function mediaImportRequest(value: unknown): PortableMediaImportRequest {
  const source = recordArgument(value, '媒体成果请求')
  if (source.fileKind !== 'IMAGE' && source.fileKind !== 'VIDEO') throw new Error('媒体成果类型无效。')
  if (source.durationSeconds !== null && typeof source.durationSeconds !== 'number') {
    throw new Error('媒体成果时长无效。')
  }
  return {
    ...resultOrigin(source), fileName: textArgument(source.fileName, '媒体成果文件名'),
    sourceUrl: textArgument(source.sourceUrl, '媒体成果地址'), fileKind: source.fileKind,
    durationSeconds: source.durationSeconds,
  }
}

function videoProductionRequest(value: unknown): PortableVideoProductionRequest {
  const source = recordArgument(value, '视频制作请求')
  const plan = recordArgument(source.plan, '视频制作计划')
  const number = (key: string): number => {
    const item = plan[key]
    if (typeof item !== 'number' || !Number.isFinite(item)) throw new Error(`视频制作字段 ${key} 无效。`)
    return item
  }
  const strings = (key: string): readonly string[] => {
    const item = plan[key]
    if (!Array.isArray(item) || !item.every((entry) => typeof entry === 'string')) throw new Error(`视频制作字段 ${key} 无效。`)
    return item
  }
  const rawClips = plan.remoteClips
  if (!Array.isArray(rawClips)) throw new Error('视频制作远程镜头无效。')
  const remoteClips = rawClips.map((clip) => {
    const item = recordArgument(clip, '远程镜头')
    return {
      sourceUrl: textArgument(item.sourceUrl, '远程镜头地址'),
      durationSeconds: typeof item.durationSeconds === 'number' ? item.durationSeconds : 0,
    }
  })
  const parsedPlan: PortableVideoProductionPlan = {
    targetDurationSeconds: number('targetDurationSeconds'), width: number('width'),
    height: number('height'), frameRate: number('frameRate'),
    visualMaterialIds: strings('visualMaterialIds'),
    audioMaterialIds: strings('audioMaterialIds'), remoteClips,
  }
  return {
    ...resultOrigin(source), fileName: textArgument(source.fileName, '视频成果文件名'),
    plan: parsedPlan,
  }
}

function resultQuery(value: unknown): PortableResultQuery {
  const source = recordArgument(value, '成果查询')
  const pageNo = source.pageNo
  const pageSize = source.pageSize
  if (typeof pageNo !== 'number' || typeof pageSize !== 'number') throw new Error('成果分页参数无效。')
  const optionalText = (key: string): string | undefined => {
    const item = source[key]
    if (item === undefined) return undefined
    if (typeof item !== 'string') throw new Error(`成果查询字段 ${key} 无效。`)
    return item
  }
  const fileKind = optionalText('fileKind')
  if (fileKind !== undefined && !['WORD', 'EXCEL', 'PPT', 'PDF', 'IMAGE', 'VIDEO', 'CODE', 'OTHER'].includes(fileKind)) {
    throw new Error('成果类型无效。')
  }
  const sortBy = optionalText('sortBy')
  if (sortBy !== undefined && !['CREATED_AT', 'FILE_NAME', 'SIZE'].includes(sortBy)) throw new Error('成果排序字段无效。')
  const sortDirection = optionalText('sortDirection')
  if (sortDirection !== undefined && sortDirection !== 'ASC' && sortDirection !== 'DESC') throw new Error('成果排序方向无效。')
  return {
    pageNo, pageSize, keyword: optionalText('keyword'),
    fileKind: fileKind as PortableResultQuery['fileKind'], assistantId: optionalText('assistantId'),
    sessionId: optionalText('sessionId'), createdFrom: optionalText('createdFrom'),
    createdTo: optionalText('createdTo'), sortBy: sortBy as PortableResultQuery['sortBy'],
    sortDirection: sortDirection as PortableResultQuery['sortDirection'],
  }
}

/**
 * 渲染进程请求的桌面能力。
 *
 * 设备指纹从当前便携根目录所在卷读取，不使用系统中其他 U 盘的标识。
 */
function registerDesktopHandlers(): void {
  ipcMain.handle('dongclaw:device-fingerprint', () => readPortableDeviceFingerprint(portableLayout))
  ipcMain.handle('dongclaw:portable-authorization', () => readPortableAuthorization(app, portableLayout))
  ipcMain.handle('dongclaw:portable-storage', () => readPortableStorage(portableLayout))
  ipcMain.handle('dongclaw:portable-temporary-storage', () => readPortableTemporaryStorage(portableLayout))
  ipcMain.handle('dongclaw:clear-portable-temporary-storage', () => clearPortableTemporaryStorage(portableLayout))
  registerMaterialHandlers(portableLayout)
  ipcMain.handle('dongclaw:create-artifact', (_event, request: unknown) =>
    resultService.create(artifactRequest(request)))
  ipcMain.handle('dongclaw:import-generated-media', (_event, request: unknown) =>
    resultService.importMedia(mediaImportRequest(request)))
  ipcMain.handle('dongclaw:produce-video', (_event, request: unknown) =>
    resultService.produceVideo(videoProductionRequest(request)))
  ipcMain.handle('dongclaw:list-results', (_event, query: unknown) =>
    resultService.page(resultQuery(query)))
  ipcMain.handle('dongclaw:read-result', (_event, fileId: unknown) =>
    resultService.find(textArgument(fileId, '成果')))
  ipcMain.handle('dongclaw:preview-result', (_event, fileId: unknown) =>
    resultService.preview(textArgument(fileId, '成果')))
  ipcMain.handle('dongclaw:reference-result', (_event, fileId: unknown, sessionId: unknown) =>
    resultService.reference(textArgument(fileId, '成果'), textArgument(sessionId, '目标会话')))
  ipcMain.handle('dongclaw:remove-result', (_event, fileId: unknown) =>
    resultService.remove(textArgument(fileId, '成果')))
  ipcMain.handle('dongclaw:export-session-markdown', (
    _event, sessionId: unknown, title: unknown, markdown: unknown,
  ) => exportSessionMarkdown(
    portableLayout,
    textArgument(sessionId, '会话'),
    textArgument(title, '会话名称'),
    textArgument(markdown, '导出内容'),
  ))
  ipcMain.handle('dongclaw:set-launch-on-startup', (_event, enabled: unknown): boolean => {
    if (typeof enabled !== 'boolean') throw new Error('开机启动设置无效。')
    const executable = process.env.PORTABLE_EXECUTABLE_FILE ?? process.execPath
    app.setLoginItemSettings({
      openAtLogin: enabled,
      path: executable,
      args: enabled ? ['--dongclaw-auto-start'] : [],
    })
    return app.getLoginItemSettings({ path: executable, args: ['--dongclaw-auto-start'] }).openAtLogin
  })
  ipcMain.handle('dongclaw:set-interface-scale', (event, scale: unknown): void => {
    const factors = { SMALL: 0.9, MEDIUM: 1, LARGE: 1.15 } as const
    if (scale !== 'SMALL' && scale !== 'MEDIUM' && scale !== 'LARGE') {
      throw new Error('界面缩放设置无效。')
    }
    event.sender.setZoomFactor(factors[scale])
  })

  ipcMain.handle('dongclaw:self-check', async () => {
    await releaseMigration
    return runAndRecordSelfCheck()
  })
  ipcMain.handle('dongclaw:client-log', (_event, entry: unknown) => clientLog.write(entry))

  ipcMain.handle('dongclaw:app-version', (): string => app.getVersion())

  ipcMain.handle('dongclaw:select-workspace', () => workspaceRegistry.select())
  ipcMain.handle('dongclaw:bind-session-workspace', (_event, sessionId: string, token: string | null) =>
    workspaceRegistry.bind(sessionId, token))
  ipcMain.handle('dongclaw:session-workspace', (_event, sessionId: string) => workspaceRegistry.find(sessionId))
  ipcMain.handle('dongclaw:workspace-list', (_event, _sessionId: unknown, path: unknown) =>
    workspaceRuntime.listDirectory(textArgument(path, '文件夹路径')))
  ipcMain.handle('dongclaw:workspace-read', (_event, _sessionId: unknown, path: unknown) =>
    workspaceRuntime.readText(textArgument(path, '文件路径')))
  ipcMain.handle('dongclaw:workspace-write', () => workspaceRuntime.writeText())
  ipcMain.handle('dongclaw:workspace-search', (_event, _sessionId: unknown, path: unknown, pattern: unknown) =>
    workspaceRuntime.search(textArgument(path, '搜索路径'), textArgument(pattern, '搜索内容')))
  ipcMain.handle('dongclaw:workspace-python', () => workspaceRuntime.runPython())

  /* 写入状态需要接入真实文件写入队列，未接入前报告空闲以外的状态都是猜测。 */
  ipcMain.handle('dongclaw:write-state', (): 'idle' | 'writing' => 'idle')

  ipcMain.handle('dongclaw:reveal-path', (_event, path: unknown): void => {
    if (typeof path === 'string' && path.length > 0) shell.showItemInFolder(path)
  })

  /* 退出前的安全检查在渲染进程完成，这里只执行退出动作。 */
  ipcMain.handle('dongclaw:quit', (): void => {
    app.quit()
  })
}

function createWindow(): void {
  const appIconPath = app.isPackaged
    ? join(process.resourcesPath, 'logo.png')
    : join(app.getAppPath(), '../assets/logo.png')
  const mainWindow = new BrowserWindow({
    width: 1360,
    height: 860,
    minWidth: 1080,
    minHeight: 700,
    title: 'dongclaw',
    icon: appIconPath,
    backgroundColor: '#ffffff',
    autoHideMenuBar: true,
    titleBarStyle: 'hidden',
    titleBarOverlay: {
      color: '#ffffff',
      symbolColor: '#24312b',
      height: 40,
    },
    webPreferences: {
      preload: join(currentDirectory, 'preload.mjs'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
    },
  })

  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    if (url.startsWith('https://')) {
      void shell.openExternal(url)
    }
    return { action: 'deny' }
  })

  const developmentUrl = process.env.VITE_DEV_SERVER_URL
  if (developmentUrl) {
    void mainWindow.loadURL(developmentUrl)
  } else {
    void mainWindow.loadURL(APPLICATION_ENTRY_URL)
  }
}

app.whenReady().then(() => {
  Menu.setApplicationMenu(null)
  registerApplicationContentProtocol(join(currentDirectory, '../dist'))
  registerResultContentProtocol(resultService)
  registerMaterialContentProtocol(portableLayout)
  registerDesktopHandlers()
  beginReleaseMigration()
  createWindow()
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) {
      createWindow()
    }
  })
})

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') {
    app.quit()
  }
})
