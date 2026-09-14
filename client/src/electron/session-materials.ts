import { randomUUID } from 'node:crypto'
import { mkdir, readFile, readdir, rename, rm, stat, writeFile } from 'node:fs/promises'
import { basename, extname, join, resolve, sep } from 'node:path'
import type { PortableLayout } from './self-check/types'

export type PortableFileKind = 'WORD' | 'EXCEL' | 'PPT' | 'PDF' | 'IMAGE' | 'VIDEO' | 'CODE' | 'OTHER'

export interface PortableSessionMaterial {
  readonly materialId: string
  readonly sessionId: string
  readonly fileName: string
  readonly fileKind: PortableFileKind
  readonly sizeBytes: string
  readonly thumbnailUrl: null
  readonly parseState: 'READY'
  readonly progressPercent: null
  readonly failureReason: null
  readonly createdAt: string
}

export interface PortableSessionMaterialContent {
  readonly materialId: string
  readonly fileName: string
  readonly fileKind: PortableFileKind
  readonly mimeType: string
  readonly bytes: Uint8Array
}

export interface PortableMessageAttachment {
  readonly messageId: string
  readonly attachmentId: string
  readonly fileName: string
  readonly fileKind: PortableFileKind
  readonly fileType: string
  readonly sizeBytes: string
}

const MAX_MATERIAL_BYTES = 200 * 1024 * 1024
const MATERIAL_NAME_SEPARATOR = '__'

function validatedSessionId(value: string): string {
  if (!/^[0-9A-HJKMNP-TV-Z]{26}$/.test(value)) throw new Error('会话标识无效')
  return value
}

function validatedMessageId(value: string): string {
  if (!/^[0-9A-HJKMNP-TV-Z]{26}$/.test(value)) throw new Error('消息标识无效')
  return value
}

function materialDirectory(layout: PortableLayout, sessionId: string): string {
  return join(layout.data, 'materials', validatedSessionId(sessionId))
}

function sentMaterialDirectory(layout: PortableLayout, sessionId: string): string {
  return join(materialDirectory(layout, sessionId), 'sent')
}

function safeFileName(value: string): string {
  const name = basename(value).trim()
  if (!name || name === '.' || name === '..' || name.length > 180) throw new Error('资料文件名无效')
  return name.replace(/[<>:"/\\|?*\u0000-\u001f]/g, '_')
}

function kind(fileName: string): PortableFileKind {
  const extension = extname(fileName).toLowerCase()
  if (['.doc', '.docx', '.odt', '.rtf'].includes(extension)) return 'WORD'
  if (['.xls', '.xlsx', '.csv', '.ods'].includes(extension)) return 'EXCEL'
  if (['.ppt', '.pptx', '.odp'].includes(extension)) return 'PPT'
  if (extension === '.pdf') return 'PDF'
  if (['.png', '.jpg', '.jpeg', '.webp', '.gif', '.bmp'].includes(extension)) return 'IMAGE'
  if (['.mp4', '.mov', '.avi', '.mkv', '.webm'].includes(extension)) return 'VIDEO'
  if (['.txt', '.md', '.json', '.xml', '.html', '.css', '.js', '.ts', '.py', '.java'].includes(extension)) return 'CODE'
  return 'OTHER'
}

function mimeType(fileName: string): string {
  const extension = extname(fileName).toLowerCase()
  if (extension === '.png') return 'image/png'
  if (extension === '.jpg' || extension === '.jpeg') return 'image/jpeg'
  if (extension === '.webp') return 'image/webp'
  if (extension === '.gif') return 'image/gif'
  if (extension === '.bmp') return 'image/bmp'
  if (extension === '.mp4') return 'video/mp4'
  if (extension === '.webm') return 'video/webm'
  if (extension === '.mov') return 'video/quicktime'
  if (extension === '.avi') return 'video/x-msvideo'
  if (extension === '.mkv') return 'video/x-matroska'
  if (extension === '.mp3') return 'audio/mpeg'
  if (extension === '.wav') return 'audio/wav'
  if (extension === '.m4a') return 'audio/mp4'
  if (extension === '.flac') return 'audio/flac'
  if (extension === '.ogg') return 'audio/ogg'
  return 'application/octet-stream'
}

async function storedMaterialPath(
  layout: PortableLayout,
  sessionId: string,
  materialId: string,
): Promise<{ readonly directory: string; readonly file: string; readonly messageId: string | null }> {
  if (!/^[0-9a-f-]{36}$/.test(materialId)) throw new Error('资料标识无效')
  const directory = materialDirectory(layout, sessionId)
  await mkdir(directory, { recursive: true })
  const prefix = `${materialId}${MATERIAL_NAME_SEPARATOR}`
  const pending = (await readdir(directory, { withFileTypes: true }))
    .find((entry) => entry.isFile() && entry.name.startsWith(prefix))
  if (pending) return checkedStoredPath(directory, pending.name, null)
  const sentDirectory = sentMaterialDirectory(layout, sessionId)
  await mkdir(sentDirectory, { recursive: true })
  const messages = (await readdir(sentDirectory, { withFileTypes: true }))
    .filter((entry) => entry.isDirectory() && /^[0-9A-HJKMNP-TV-Z]{26}$/.test(entry.name))
  for (const message of messages) {
    const messageDirectory = join(sentDirectory, message.name)
    const file = (await readdir(messageDirectory, { withFileTypes: true }))
      .find((entry) => entry.isFile() && entry.name.startsWith(prefix))
    if (file) return checkedStoredPath(messageDirectory, file.name, message.name)
  }
  throw new Error('本地资料不存在')
}

function checkedStoredPath(
  directory: string,
  file: string,
  messageId: string | null,
): { readonly directory: string; readonly file: string; readonly messageId: string | null } {
  const target = resolve(directory, file)
  if (!`${target}${sep}`.toLowerCase().startsWith(`${resolve(directory)}${sep}`.toLowerCase())) {
    throw new Error('资料路径越界')
  }
  return { directory, file, messageId }
}

async function response(sessionId: string, directory: string, storedName: string): Promise<PortableSessionMaterial> {
  const separator = storedName.indexOf(MATERIAL_NAME_SEPARATOR)
  if (separator < 1) throw new Error('本地资料文件名无效')
  const materialId = storedName.slice(0, separator)
  const fileName = storedName.slice(separator + MATERIAL_NAME_SEPARATOR.length)
  const information = await stat(join(directory, storedName))
  return {
    materialId,
    sessionId,
    fileName,
    fileKind: kind(fileName),
    sizeBytes: String(information.size),
    thumbnailUrl: null,
    parseState: 'READY',
    progressPercent: null,
    failureReason: null,
    createdAt: information.birthtime.toISOString(),
  }
}

export async function listSessionMaterials(
  layout: PortableLayout,
  sessionId: string,
): Promise<readonly PortableSessionMaterial[]> {
  const directory = materialDirectory(layout, sessionId)
  await mkdir(directory, { recursive: true })
  const files = (await readdir(directory, { withFileTypes: true }))
    .filter((entry) => entry.isFile() && entry.name.includes(MATERIAL_NAME_SEPARATOR))
    .map((entry) => entry.name)
  const materials = await Promise.all(files.map((file) => response(sessionId, directory, file)))
  return materials.sort((left, right) => right.createdAt.localeCompare(left.createdAt))
}

export async function listMessageAttachments(
  layout: PortableLayout,
  sessionId: string,
): Promise<readonly PortableMessageAttachment[]> {
  const directory = sentMaterialDirectory(layout, sessionId)
  await mkdir(directory, { recursive: true })
  const messages = (await readdir(directory, { withFileTypes: true }))
    .filter((entry) => entry.isDirectory() && /^[0-9A-HJKMNP-TV-Z]{26}$/.test(entry.name))
  const attachments: PortableMessageAttachment[] = []
  for (const message of messages) {
    const messageDirectory = join(directory, message.name)
    const files = (await readdir(messageDirectory, { withFileTypes: true }))
      .filter((entry) => entry.isFile() && entry.name.includes(MATERIAL_NAME_SEPARATOR))
    for (const file of files) {
      const material = await response(sessionId, messageDirectory, file.name)
      attachments.push({
        messageId: message.name,
        attachmentId: material.materialId,
        fileName: material.fileName,
        fileKind: material.fileKind,
        fileType: mimeType(material.fileName),
        sizeBytes: material.sizeBytes,
      })
    }
  }
  return attachments
}

export async function bindSessionMaterials(
  layout: PortableLayout,
  sessionId: string,
  messageId: string,
  materialIds: readonly string[],
): Promise<void> {
  const targetMessageId = validatedMessageId(messageId)
  const uniqueIds = [...new Set(materialIds)]
  if (uniqueIds.length !== materialIds.length) throw new Error('资料编号不能重复')
  const stored = await Promise.all(uniqueIds.map((id) => storedMaterialPath(layout, sessionId, id)))
  if (stored.some((item) => item.messageId !== null && item.messageId !== targetMessageId)) {
    throw new Error('资料已经附加到其他消息')
  }
  const targetDirectory = join(sentMaterialDirectory(layout, sessionId), targetMessageId)
  await mkdir(targetDirectory, { recursive: true })
  for (const item of stored) {
    if (item.messageId === targetMessageId) continue
    await rename(resolve(item.directory, item.file), join(targetDirectory, item.file))
  }
}

export async function storeSessionMaterial(
  layout: PortableLayout,
  sessionId: string,
  fileName: string,
  bytes: Uint8Array,
): Promise<PortableSessionMaterial> {
  if (!(bytes instanceof Uint8Array) || bytes.byteLength === 0) throw new Error('资料文件为空')
  if (bytes.byteLength > MAX_MATERIAL_BYTES) throw new Error('单个资料文件不能超过 200 MB')
  const directory = materialDirectory(layout, sessionId)
  await mkdir(directory, { recursive: true })
  const storedName = `${randomUUID()}${MATERIAL_NAME_SEPARATOR}${safeFileName(fileName)}`
  await writeFile(join(directory, storedName), bytes, { flag: 'wx' })
  return response(sessionId, directory, storedName)
}

export async function removeSessionMaterial(
  layout: PortableLayout,
  sessionId: string,
  materialId: string,
): Promise<void> {
  const stored = await storedMaterialPath(layout, sessionId, materialId)
  await rm(resolve(stored.directory, stored.file))
}

export async function readSessionMaterial(
  layout: PortableLayout,
  sessionId: string,
  materialId: string,
): Promise<PortableSessionMaterialContent> {
  const stored = await storedMaterialPath(layout, sessionId, materialId)
  const separator = stored.file.indexOf(MATERIAL_NAME_SEPARATOR)
  const fileName = stored.file.slice(separator + MATERIAL_NAME_SEPARATOR.length)
  const fileKind = kind(fileName)
  const mediaType = mimeType(fileName)
  const bytes = fileKind === 'IMAGE'
    ? await readFile(resolve(stored.directory, stored.file))
    : new Uint8Array()
  if (fileKind === 'IMAGE' && bytes.byteLength > 8 * 1024 * 1024) {
    throw new Error('单张参考图片不能超过 8 MB')
  }
  return { materialId, fileName, fileKind, mimeType: mediaType, bytes }
}

export async function resolveSessionMaterialFile(
  layout: PortableLayout,
  sessionId: string,
  materialId: string,
): Promise<{ readonly path: string; readonly fileName: string; readonly mimeType: string }> {
  const stored = await storedMaterialPath(layout, sessionId, materialId)
  const separator = stored.file.indexOf(MATERIAL_NAME_SEPARATOR)
  const fileName = stored.file.slice(separator + MATERIAL_NAME_SEPARATOR.length)
  return { path: resolve(stored.directory, stored.file), fileName, mimeType: mimeType(fileName) }
}
