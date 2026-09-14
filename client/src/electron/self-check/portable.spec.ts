import { describe, expect, it } from 'vitest'
import { mkdtemp, rm } from 'node:fs/promises'
import { join } from 'node:path'
import { portableVolumeRoot, readPortableDeviceFingerprint } from './portable'
import { portableProcessEnvironment } from './process-environment'
import type { PortableLayout } from './types'

describe('U 盘卷指纹探针', () => {
  it('只提取 Windows 卷根目录', () => {
    expect(portableVolumeRoot('H:\\dongclaw')).toBe('H:\\')
  })

  it('拒绝没有 Windows 盘符的路径', () => {
    expect(portableVolumeRoot('dongclaw')).toBeNull()
  })

  it('工具进程不继承用户环境并把临时目录固定到便携盘', () => {
    const root = 'H:\\dongclaw'
    const layout: PortableLayout = {
      root,
      data: join(root, 'dongclaw-data'),
      workspaces: join(root, 'dongclaw-data', 'workspaces'),
      resources: join(root, 'resources'),
      tools: join(root, 'tools'),
    }
    const environment = portableProcessEnvironment(layout)

    expect(environment.PATH).toBe('H:\\dongclaw\\tools\\python;H:\\dongclaw\\tools\\rg')
    expect(environment.TEMP).toBe('H:\\dongclaw\\dongclaw-data\\temp')
    expect(environment).not.toHaveProperty('HOME')
    expect(environment).not.toHaveProperty('USERPROFILE')
    expect(environment).not.toHaveProperty('PYTHONPATH')
    expect(environment).not.toHaveProperty('RIPGREP_CONFIG_PATH')
  })

  it('在 Windows 上真实调用便携 Python 读取当前卷指纹', async () => {
    if (process.platform !== 'win32') return
    const projectRoot = join(import.meta.dirname, '..', '..', '..')
    const data = await mkdtemp(join(projectRoot, '.portable-test-'))
    const layout: PortableLayout = {
      root: projectRoot,
      data,
      workspaces: join(data, 'workspaces'),
      resources: join(projectRoot, 'runtime'),
      tools: join(projectRoot, 'runtime', 'tools'),
    }

    try {
      await expect(readPortableDeviceFingerprint(layout)).resolves.toMatch(/^[0-9a-f]{64}$/)
    } finally {
      await rm(data, { recursive: true, force: true })
    }
  })
})
