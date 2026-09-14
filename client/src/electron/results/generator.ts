import { execFile } from 'node:child_process'
import { randomUUID } from 'node:crypto'
import { mkdir, rm, stat, writeFile } from 'node:fs/promises'
import { extname, join, resolve, sep } from 'node:path'
import { portableProcessEnvironment, portableTemporaryRoot } from '../self-check/process-environment'
import type { PortableLayout } from '../self-check/types'
import { isTextArtifact, MAX_ARTIFACT_BYTES } from './paths'

export async function generateArtifact(
  layout: PortableLayout,
  target: string,
  content: string,
): Promise<void> {
  const contentBytes = Buffer.byteLength(content, 'utf8')
  if (!content.trim()) throw new Error('成果内容为空。')
  if (contentBytes > MAX_ARTIFACT_BYTES) throw new Error('单个成果源内容不能超过 16 MB。')
  await mkdir(resolve(target, '..'), { recursive: true })
  if (isTextArtifact(target)) {
    await writeFile(target, content, { encoding: 'utf8', flag: 'wx' })
    return
  }

  const extension = extname(target).toLowerCase()
  const temporaryRoot = portableTemporaryRoot(layout)
  await mkdir(temporaryRoot, { recursive: true })
  const input = join(temporaryRoot, `artifact-${randomUUID()}.json`)
  await writeFile(input, JSON.stringify({ content }), { encoding: 'utf8', flag: 'wx' })
  try {
    await runGenerator(layout, input, target)
  } finally {
    await rm(input, { force: true })
  }
  const information = await stat(target)
  if (!information.isFile() || information.size === 0) throw new Error('成果生成器没有产生有效文件。')
}

async function runGenerator(layout: PortableLayout, input: string, target: string): Promise<void> {
  const executable = resolve(layout.tools, 'python', 'python.exe')
  const script = resolve(layout.tools, 'artifact', 'create_artifact.py')
  const toolRoot = `${resolve(layout.tools)}${sep}`.toLowerCase()
  if (!`${executable}${sep}`.toLowerCase().startsWith(toolRoot)
    || !`${script}${sep}`.toLowerCase().startsWith(toolRoot)) {
    throw new Error('拒绝执行 U 盘工具目录之外的成果生成器。')
  }
  await new Promise<void>((resolveResult, reject) => {
    execFile(executable, ['-I', '-B', script, '--input', input, '--output', target], {
      cwd: layout.root,
      env: portableProcessEnvironment(layout),
      encoding: 'utf8',
      windowsHide: true,
      timeout: 120_000,
      maxBuffer: 2 * 1024 * 1024,
    }, (error, stdout, stderr) => {
      if (error) return reject(new Error(String(stderr || stdout || error.message).trim()))
      resolveResult()
    })
  })
}
