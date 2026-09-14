import { execFile } from 'node:child_process'
import { mkdir, readdir, readFile } from 'node:fs/promises'
import { isAbsolute, join, resolve, sep } from 'node:path'
import { portableProcessEnvironment, portableTemporaryRoot } from './process-environment'
import type { LocalCheckKey, LocalCheckResult, PortableLayout } from './types'

const TOOL_CHECK_KEYS = [
  'PYTHON_RUNTIME', 'RIPGREP', 'OFFICE_PYTHON_PACKAGES', 'MEDIA_TOOLS',
] as const satisfies readonly LocalCheckKey[]

type ToolCheckKey = typeof TOOL_CHECK_KEYS[number]

interface ToolProbe {
  readonly id: string
  readonly label: string
  readonly roots: readonly string[]
  readonly localCheckKey: ToolCheckKey
  readonly executable: string
  readonly arguments: readonly string[]
  readonly expectedOutput: string
  readonly successDetail: string
}

interface ProbeExecution {
  readonly probe: ToolProbe
  readonly failure?: string
}

function record(value: unknown, label: string): Record<string, unknown> {
  if (!value || typeof value !== 'object' || Array.isArray(value)) throw new Error(`${label}格式无效`)
  return value as Record<string, unknown>
}

function text(source: Record<string, unknown>, key: string, label: string): string {
  const value = source[key]
  if (typeof value !== 'string' || !value.trim()) throw new Error(`${label}.${key}不能为空`)
  return value
}

function strings(source: Record<string, unknown>, key: string, label: string): readonly string[] {
  const value = source[key]
  if (!Array.isArray(value) || !value.every((item) => typeof item === 'string')) {
    throw new Error(`${label}.${key}必须是字符串数组`)
  }
  return value
}

function relativePath(value: string, label: string): string {
  const parts = value.replace(/\\/g, '/').split('/').filter(Boolean)
  if (isAbsolute(value) || parts.length === 0 || parts.includes('..')) throw new Error(`${label}路径无效：${value}`)
  return join(...parts)
}

function parseProbe(value: unknown, index: number): ToolProbe {
  const label = `工具探针[${index}]`
  const source = record(value, label)
  const localCheckKey = text(source, 'localCheckKey', label)
  if (!TOOL_CHECK_KEYS.includes(localCheckKey as ToolCheckKey)) {
    throw new Error(`${label}.localCheckKey无效：${localCheckKey}`)
  }
  const roots = strings(source, 'roots', label)
  roots.forEach((root) => relativePath(root, `${label}.roots`))
  const executable = text(source, 'executable', label)
  relativePath(executable, `${label}.executable`)
  return {
    id: text(source, 'id', label),
    label: text(source, 'label', label),
    roots,
    localCheckKey: localCheckKey as ToolCheckKey,
    executable,
    arguments: strings(source, 'arguments', label),
    expectedOutput: text(source, 'expectedOutput', label),
    successDetail: text(source, 'successDetail', label),
  }
}

async function registeredProbes(layout: PortableLayout): Promise<readonly ToolProbe[]> {
  const path = join(layout.tools, 'tool-probes.json')
  const source = record(JSON.parse(await readFile(path, 'utf8')) as unknown, '工具探针注册表')
  if (source.version !== 1 || !Array.isArray(source.probes)) throw new Error(`工具探针注册表格式无效：${path}`)
  const probes = source.probes.map(parseProbe)
  if (probes.length === 0) throw new Error('工具探针注册表为空')
  const identifiers = probes.map((probe) => probe.id)
  if (new Set(identifiers).size !== identifiers.length) throw new Error('工具探针编号重复')
  const actual = new Set((await readdir(layout.tools, { withFileTypes: true }))
    .filter((entry) => entry.isDirectory()).map((entry) => entry.name))
  const registered = new Set(probes.flatMap((probe) => [...probe.roots]))
  const missing = [...actual].filter((root) => !registered.has(root))
  const stale = [...registered].filter((root) => !actual.has(root))
  if (missing.length || stale.length) {
    throw new Error(`U 盘工具目录与探针注册不一致：未登记=${missing.join(',')}，不存在=${stale.join(',')}`)
  }
  return probes
}

function expandArgument(value: string, layout: PortableLayout): string {
  return value.replaceAll('{tools}/', `${layout.tools}${sep}`).replaceAll('{tools}', layout.tools)
}

async function executeProbe(layout: PortableLayout, probe: ToolProbe): Promise<ProbeExecution> {
  const toolRoot = `${resolve(layout.tools)}${sep}`.toLowerCase()
  const executable = resolve(layout.tools, relativePath(probe.executable, probe.label))
  if (!executable.toLowerCase().startsWith(toolRoot)) {
    return { probe, failure: `拒绝执行 U 盘之外的工具：${executable}` }
  }
  return new Promise((complete) => {
    execFile(executable, probe.arguments.map((argument) => expandArgument(argument, layout)), {
      cwd: layout.root,
      env: portableProcessEnvironment(layout),
      windowsHide: true,
      timeout: 20_000,
    }, (error, stdout, stderr) => {
      const output = `${stdout}\n${stderr}`.trim()
      if (error) return complete({ probe, failure: `${executable}：${error.name}: ${error.message}` })
      if (!output.includes(probe.expectedOutput)) {
        return complete({ probe, failure: `${probe.label}输出缺少 ${probe.expectedOutput}` })
      }
      complete({ probe })
    })
  })
}

export async function registeredToolChecks(layout: PortableLayout): Promise<readonly LocalCheckResult[]> {
  try {
    await mkdir(portableTemporaryRoot(layout), { recursive: true })
    const probes = await registeredProbes(layout)
    const executions = await Promise.all(probes.map((probe) => executeProbe(layout, probe)))
    return TOOL_CHECK_KEYS.map((key) => {
      const group = executions.filter((execution) => execution.probe.localCheckKey === key)
      const failed = group.find((execution) => execution.failure)
      if (group.length === 0) return { key, state: 'FAILED', technicalDetail: `没有为 ${key} 注册工具探针` }
      if (failed) return { key, state: 'FAILED', technicalDetail: failed.failure ?? `${key}检查失败` }
      return {
        key,
        state: 'PASSED',
        technicalDetail: group.map((execution) => execution.probe.successDetail).join('；'),
      }
    })
  } catch (error) {
    const detail = error instanceof Error ? `${error.name}: ${error.message}` : String(error)
    return TOOL_CHECK_KEYS.map((key) => ({ key, state: 'FAILED', technicalDetail: detail }))
  }
}
