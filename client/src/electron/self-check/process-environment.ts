import { join } from 'node:path'
import type { PortableLayout } from './types'

/** 子进程只继承 Windows 运行所需变量，工具、缓存与临时文件均固定到便携目录。 */
export function portableProcessEnvironment(layout: PortableLayout): NodeJS.ProcessEnv {
  const pythonRoot = join(layout.tools, 'python')
  const temporaryRoot = join(layout.data, 'temp')
  const environment: NodeJS.ProcessEnv = {
    PATH: [pythonRoot, join(layout.tools, 'rg')].join(';'),
    PYTHONHOME: pythonRoot,
    PYTHONDONTWRITEBYTECODE: '1',
    PYTHONIOENCODING: 'utf-8',
    PYTHONNOUSERSITE: '1',
    PYTHONUTF8: '1',
    TEMP: temporaryRoot,
    TMP: temporaryRoot,
  }
  for (const key of ['SystemRoot', 'WINDIR', 'ComSpec', 'PATHEXT']) {
    const value = process.env[key]
    if (value) environment[key] = value
  }
  return environment
}

export function portableTemporaryRoot(layout: PortableLayout): string {
  return join(layout.data, 'temp')
}
