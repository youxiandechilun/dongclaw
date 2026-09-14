import { isAbsolute, resolve } from 'node:path'

export interface KnownWindowsDirectories {
  readonly desktop: string
  readonly downloads: string
  readonly documents: string
}

const ALIASES: Readonly<Record<string, keyof KnownWindowsDirectories>> = {
  '桌面': 'desktop',
  'desktop': 'desktop',
  '下载': 'downloads',
  '下载目录': 'downloads',
  'downloads': 'downloads',
  '文档': 'documents',
  '我的文档': 'documents',
  'documents': 'documents',
}

/** 把绝对路径或“桌面/下载/文档”别名转换为只读访问目标。 */
export function resolveReadOnlyPath(
  requestedPath: string,
  directories: KnownWindowsDirectories,
): string {
  const value = requestedPath.trim().replace(/^["']|["']$/g, '')
  if (!value || value.includes('\0')) throw new Error('本地读取路径无效。')
  if (/^\\\\[.?]\\/u.test(value)) throw new Error('不允许访问 Windows 设备路径。')
  if (isAbsolute(value) || /^[A-Za-z]:[\\/]/u.test(value)) return resolve(value)

  const normalized = value.replace(/^我的(?=桌面|下载)/u, '')
  const lowered = normalized.toLocaleLowerCase('zh-CN')
  const alias = Object.keys(ALIASES).sort((left, right) => right.length - left.length)
    .find((candidate) => lowered === candidate || lowered.startsWith(candidate))
  if (!alias) {
    throw new Error('请提供 Windows 绝对路径，或使用“桌面/下载/文档”开头的路径。')
  }
  const remainder = normalized.slice(alias.length)
    .replace(/^(?:上|里|中的)?[：:\\/，,\s]*/u, '')
  return resolve(directories[ALIASES[alias]], remainder)
}
