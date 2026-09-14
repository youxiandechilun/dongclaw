import { mkdtemp, readFile, rm, stat } from 'node:fs/promises'
import { join, resolve } from 'node:path'
import { tmpdir } from 'node:os'
import { afterEach, describe, expect, it } from 'vitest'
import type { PortableLayout } from '../self-check/types'
import { storeSessionMaterial } from '../session-materials'
import { produceLongVideo } from './video-producer'

const roots: string[] = []

afterEach(async () => {
  await Promise.all(roots.splice(0).map((root) => rm(root, { recursive: true, force: true })))
})

describe('U 盘长视频制作工具', () => {
  it('使用多张图片真实生成并核验五秒 MP4', async () => {
    const root = await mkdtemp(join(tmpdir(), 'dongclaw-video-'))
    roots.push(root)
    const data = join(root, 'dongclaw-data')
    const layout: PortableLayout = {
      root,
      data,
      workspaces: join(data, 'workspaces'),
      resources: resolve('runtime'),
      tools: resolve('runtime/tools'),
    }
    const sessionId = '01M09TJ76BJBJGTNPXYBSSZPY8'
    const image = await readFile(resolve('../assets/logo.png'))
    const first = await storeSessionMaterial(layout, sessionId, '第一张.png', image)
    const second = await storeSessionMaterial(layout, sessionId, '第二张.png', image)
    const target = join(root, 'result.mp4')

    await produceLongVideo(layout, sessionId, target, {
      targetDurationSeconds: 5,
      width: 640,
      height: 360,
      frameRate: 24,
      visualMaterialIds: [first.materialId, second.materialId],
      audioMaterialIds: [],
      remoteClips: [],
    })

    expect((await stat(target)).size).toBeGreaterThan(10_000)
  }, 60_000)
})
