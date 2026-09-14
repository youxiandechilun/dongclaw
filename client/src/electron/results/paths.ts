import { lstat, realpath } from 'node:fs/promises'
import { basename, extname, relative, resolve, sep } from 'node:path'
import type { PortableResultKind } from './types'

export const INDEX_FILE = '.results-index.json'
export const MAX_ARTIFACT_BYTES = 16 * 1024 * 1024
const OFFICE_EXTENSIONS = new Set(['.docx', '.pdf', '.xlsx', '.pptx'])
const TEXT_EXTENSIONS = new Set([
  '.txt', '.md', '.csv', '.json', '.jsonl', '.xml', '.yaml', '.yml', '.toml',
  '.ini', '.conf', '.log', '.html', '.htm', '.css', '.scss', '.less', '.js',
  '.mjs', '.cjs', '.jsx', '.ts', '.tsx', '.vue', '.py', '.java', '.kt', '.kts',
  '.go', '.rs', '.c', '.h', '.cpp', '.hpp', '.cs', '.php', '.rb', '.swift',
  '.sql', '.sh', '.bash', '.ps1', '.bat', '.cmd',
])

export function safeSegment(value: string, fallback: string, maximum = 80): string {
  const cleaned = value.trim().replace(/[<>:"/\\|?*\u0000-\u001f]/g, '_').replace(/[. ]+$/g, '')
  return cleaned.slice(0, maximum) || fallback
}

export function safeArtifactName(value: string): string {
  const name = safeSegment(basename(value), '未命名成果', 160)
  const extension = extname(name).toLowerCase()
  if (!OFFICE_EXTENSIONS.has(extension) && !TEXT_EXTENSIONS.has(extension)) {
    throw new Error('当前成果格式不受支持，请使用办公文档、文本、数据或常见代码文件格式。')
  }
  return name
}

export function safeMediaName(value: string, kind: 'IMAGE' | 'VIDEO'): string {
  const name = safeSegment(basename(value), kind === 'IMAGE' ? '生成图片.jpg' : '生成视频.mp4', 160)
  const extension = extname(name).toLowerCase()
  const allowed = kind === 'IMAGE'
    ? ['.jpg', '.jpeg', '.png', '.webp', '.gif']
    : ['.mp4', '.webm']
  if (!allowed.includes(extension)) throw new Error('媒体成果文件格式无效。')
  return name
}

export function isTextArtifact(fileName: string): boolean {
  return TEXT_EXTENSIONS.has(extname(fileName).toLowerCase())
}

export function resultKind(fileName: string): PortableResultKind {
  const extension = extname(fileName).toLowerCase()
  if (extension === '.docx') return 'WORD'
  if (extension === '.xlsx' || extension === '.csv') return 'EXCEL'
  if (extension === '.pptx') return 'PPT'
  if (extension === '.pdf') return 'PDF'
  if (TEXT_EXTENSIONS.has(extension)) return 'CODE'
  return 'OTHER'
}

export function kindDirectory(kind: PortableResultKind): string {
  return {
    WORD: 'Word文档', EXCEL: 'Excel表格', PPT: '演示文稿', PDF: 'PDF文档',
    IMAGE: '图片', VIDEO: '视频', CODE: '代码与文本', OTHER: '其他',
  }[kind]
}

export async function assertRegularFileInside(root: string, target: string): Promise<void> {
  const rootPath = resolve(root)
  const targetPath = resolve(target)
  const relation = relative(rootPath, targetPath)
  if (!relation || relation === '..' || relation.startsWith(`..${sep}`)) throw new Error('成果路径越界。')
  const information = await lstat(targetPath)
  if (!information.isFile() || information.isSymbolicLink()) throw new Error('成果文件无效。')
  const actual = await realpath(targetPath)
  const actualRelation = relative(await realpath(rootPath), actual)
  if (actualRelation === '..' || actualRelation.startsWith(`..${sep}`)) throw new Error('成果文件指向 U 盘目录之外。')
}
