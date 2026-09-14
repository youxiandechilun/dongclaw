import { randomUUID } from 'node:crypto'
import { access, mkdir, open, readFile, rm, stat } from 'node:fs/promises'
import { join, parse } from 'node:path'
import type { PortableLayout } from '../self-check/types'
import { storeSessionMaterial } from '../session-materials'
import { generateArtifact } from './generator'
import { importGeneratedMedia } from './media-importer'
import { produceLongVideo } from './video-producer'
import { extractOfficePreview } from './office-preview'
import { assertRegularFileInside, isTextArtifact, kindDirectory, resultKind, safeArtifactName, safeMediaName, safeSegment } from './paths'
import { PortableResultRegistry } from './registry'
import type {
  PortableArtifactRequest, PortableMediaImportRequest, PortableResultFile, PortableResultPage,
  PortableResultPreview, PortableResultQuery, PortableVideoProductionRequest,
} from './types'

const MAX_TEXT_PREVIEW_BYTES = 2 * 1024 * 1024

export class PortableResultService {
  private readonly registry: PortableResultRegistry

  constructor(private readonly layout: PortableLayout) {
    this.registry = new PortableResultRegistry(layout)
  }

  async create(request: PortableArtifactRequest): Promise<PortableResultFile> {
    validateRequest(request)
    const now = new Date()
    const fileName = safeArtifactName(request.fileName)
    const kind = resultKind(fileName)
    const date = [String(now.getFullYear()), String(now.getMonth() + 1).padStart(2, '0'), String(now.getDate()).padStart(2, '0')]
    const directory = join(
      this.registry.root(), ...date,
      safeSegment(request.assistantName, '未命名dong虾'), kindDirectory(kind),
    )
    await mkdir(directory, { recursive: true })
    const target = await createAtAvailablePath(
      directory, fileName,
      (candidate) => generateArtifact(this.layout, candidate, request.content),
    )
    await assertRegularFileInside(this.registry.root(), target)
    const size = (await stat(target)).size
    const item: PortableResultFile = {
      fileId: randomUUID(), fileName: parse(target).base, fileKind: kind,
      sizeBytes: String(size), thumbnailUrl: null,
      assistantId: request.assistantId, assistantKind: request.assistantKind,
      assistantName: request.assistantName, assistantAvatarUrl: request.assistantAvatarUrl,
      sessionId: request.sessionId, sessionTitle: request.sessionTitle,
      taskId: request.taskId, consumedPoints: null, localPath: target,
      durationSeconds: null, createdAt: now.toISOString(),
    }
    try {
      await this.registry.add(item)
      return item
    } catch (error) {
      await rm(target, { force: true })
      throw error
    }
  }

  async importMedia(request: PortableMediaImportRequest): Promise<PortableResultFile> {
    validateOrigin(request)
    if (!Number.isInteger(request.durationSeconds ?? 0) || (request.durationSeconds ?? 0) < 0) {
      throw new Error('媒体成果时长无效。')
    }
    const now = new Date()
    const fileName = safeMediaName(request.fileName, request.fileKind)
    const date = [String(now.getFullYear()), String(now.getMonth() + 1).padStart(2, '0'), String(now.getDate()).padStart(2, '0')]
    const directory = join(this.registry.root(), ...date,
      safeSegment(request.assistantName, '未命名dong虾'), kindDirectory(request.fileKind))
    await mkdir(directory, { recursive: true })
    const target = await createAtAvailablePath(
      directory, fileName,
      (candidate) => importGeneratedMedia(candidate, request.sourceUrl, request.fileKind),
    )
    await assertRegularFileInside(this.registry.root(), target)
    const item: PortableResultFile = {
      fileId: randomUUID(), fileName: parse(target).base, fileKind: request.fileKind,
      sizeBytes: String((await stat(target)).size), thumbnailUrl: null,
      assistantId: request.assistantId, assistantKind: request.assistantKind,
      assistantName: request.assistantName, assistantAvatarUrl: request.assistantAvatarUrl,
      sessionId: request.sessionId, sessionTitle: request.sessionTitle,
      taskId: request.taskId, consumedPoints: null, localPath: target,
      durationSeconds: request.durationSeconds, createdAt: now.toISOString(),
    }
    try {
      await this.registry.add(item)
      return item
    } catch (error) {
      await rm(target, { force: true })
      throw error
    }
  }

  async produceVideo(request: PortableVideoProductionRequest): Promise<PortableResultFile> {
    validateOrigin(request)
    const now = new Date()
    const fileName = safeMediaName(request.fileName, 'VIDEO')
    const date = [String(now.getFullYear()), String(now.getMonth() + 1).padStart(2, '0'), String(now.getDate()).padStart(2, '0')]
    const directory = join(this.registry.root(), ...date,
      safeSegment(request.assistantName, '未命名dong虾'), kindDirectory('VIDEO'))
    await mkdir(directory, { recursive: true })
    const target = await createAtAvailablePath(
      directory, fileName,
      (candidate) => produceLongVideo(this.layout, request.sessionId, candidate, request.plan),
    )
    await assertRegularFileInside(this.registry.root(), target)
    const item: PortableResultFile = {
      fileId: randomUUID(), fileName: parse(target).base, fileKind: 'VIDEO',
      sizeBytes: String((await stat(target)).size), thumbnailUrl: null,
      assistantId: request.assistantId, assistantKind: request.assistantKind,
      assistantName: request.assistantName, assistantAvatarUrl: request.assistantAvatarUrl,
      sessionId: request.sessionId, sessionTitle: request.sessionTitle,
      taskId: request.taskId, consumedPoints: null, localPath: target,
      durationSeconds: request.plan.targetDurationSeconds, createdAt: now.toISOString(),
    }
    try {
      await this.registry.add(item)
      return item
    } catch (error) {
      await rm(target, { force: true })
      throw error
    }
  }

  async page(query: PortableResultQuery): Promise<PortableResultPage> {
    validateQuery(query)
    const keyword = query.keyword?.trim().toLocaleLowerCase('zh-CN')
    let items = (await this.registry.list()).filter((item) => {
      if (keyword && !item.fileName.toLocaleLowerCase('zh-CN').includes(keyword)) return false
      if (query.fileKind && item.fileKind !== query.fileKind) return false
      if (query.assistantId && item.assistantId !== query.assistantId) return false
      if (query.sessionId && item.sessionId !== query.sessionId) return false
      if (query.createdFrom && item.createdAt < query.createdFrom) return false
      if (query.createdTo && item.createdAt > query.createdTo) return false
      return true
    })
    const direction = query.sortDirection === 'ASC' ? 1 : -1
    items = items.sort((left, right) => direction * compare(left, right, query.sortBy ?? 'CREATED_AT'))
    const start = (query.pageNo - 1) * query.pageSize
    return {
      items: items.slice(start, start + query.pageSize), pageNo: query.pageNo,
      pageSize: query.pageSize, total: String(items.length),
      totalPages: Math.max(1, Math.ceil(items.length / query.pageSize)),
    }
  }

  find(fileId: string): Promise<PortableResultFile> {
    return this.registry.find(fileId)
  }

  async preview(fileId: string): Promise<PortableResultPreview> {
    const item = await this.registry.find(fileId)
    if (item.fileKind === 'IMAGE') {
      const information = await stat(item.localPath)
      if (information.size > 20 * 1024 * 1024) throw new Error('图片成果超过 20 MB，不能在客户端内预览。')
      const extension = parse(item.fileName).ext.toLowerCase()
      const mime = extension === '.png' ? 'image/png'
        : extension === '.webp' ? 'image/webp'
          : extension === '.gif' ? 'image/gif' : 'image/jpeg'
      const dataUrl = `data:${mime};base64,${(await readFile(item.localPath)).toString('base64')}`
      return {
        fileId, pageCount: 1, pageImageUrls: [dataUrl],
        textContent: null, officePreview: null,
      }
    }
    if (item.fileKind === 'WORD' || item.fileKind === 'EXCEL' || item.fileKind === 'PPT') {
      return {
        fileId, pageCount: 0, pageImageUrls: [], textContent: null,
        officePreview: await extractOfficePreview(this.layout, item.localPath),
      }
    }
    if (!isTextArtifact(item.fileName)) {
      return {
        fileId, pageCount: 0, pageImageUrls: [],
        textContent: null, officePreview: null,
      }
    }
    const information = await stat(item.localPath)
    if (information.size > MAX_TEXT_PREVIEW_BYTES) throw new Error('文本成果超过 2 MB，不能在客户端内预览。')
    return {
      fileId, pageCount: 1, pageImageUrls: [],
      textContent: await readFile(item.localPath, 'utf8'), officePreview: null,
    }
  }

  async reference(fileId: string, targetSessionId: string) {
    const item = await this.registry.find(fileId)
    await assertRegularFileInside(this.registry.root(), item.localPath)
    return storeSessionMaterial(this.layout, targetSessionId, item.fileName, await readFile(item.localPath))
  }

  async remove(fileId: string): Promise<void> {
    const item = await this.registry.find(fileId)
    await assertRegularFileInside(this.registry.root(), item.localPath)
    await rm(item.localPath)
    await this.registry.remove(fileId)
  }
}

function validateOrigin(request: PortableArtifactRequest | PortableMediaImportRequest | PortableVideoProductionRequest): void {
  const required = [request.taskId, request.sessionId, request.sessionTitle, request.assistantId, request.assistantName]
  if (required.some((value) => !value.trim())) throw new Error('成果来源信息不完整。')
}

function validateRequest(request: PortableArtifactRequest): void {
  validateOrigin(request)
  if (request.content.length > 16 * 1024 * 1024) throw new Error('成果内容过长。')
}

function validateQuery(query: PortableResultQuery): void {
  if (!Number.isInteger(query.pageNo) || query.pageNo < 1
    || !Number.isInteger(query.pageSize) || query.pageSize < 1 || query.pageSize > 100) {
    throw new Error('成果分页参数无效。')
  }
}

function compare(left: PortableResultFile, right: PortableResultFile, sortBy: 'CREATED_AT' | 'FILE_NAME' | 'SIZE'): number {
  if (sortBy === 'FILE_NAME') return left.fileName.localeCompare(right.fileName, 'zh-CN')
  if (sortBy === 'SIZE') return Number(BigInt(left.sizeBytes) - BigInt(right.sizeBytes))
  return left.createdAt.localeCompare(right.createdAt)
}

async function createAtAvailablePath(
  directory: string,
  fileName: string,
  create: (target: string) => Promise<void>,
): Promise<string> {
  const parsed = parse(fileName)
  for (let sequence = 1; sequence <= 999; sequence += 1) {
    const name = sequence === 1 ? fileName : `${parsed.name} (${sequence})${parsed.ext}`
    const target = join(directory, name)
    const reservation = `${target}.dongclaw-reservation`
    let handle
    try {
      handle = await open(reservation, 'wx')
    } catch (error) {
      if (errorCode(error) === 'EEXIST') continue
      throw error
    }
    try {
      try {
        await access(target)
        continue
      } catch (error) {
        if (errorCode(error) !== 'ENOENT') throw error
      }
      try {
        await create(target)
        return target
      } catch (error) {
        await rm(target, { force: true })
        throw error
      }
    } finally {
      await handle.close()
      await rm(reservation, { force: true })
    }
  }
  throw new Error('同名成果文件过多，请更换文件名。')
}

function errorCode(error: unknown): string | null {
  if (typeof error !== 'object' || error === null || !('code' in error)) return null
  return typeof error.code === 'string' ? error.code : null
}
