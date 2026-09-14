import { execFile } from 'node:child_process'
import { mkdir, rm, writeFile } from 'node:fs/promises'
import { join } from 'node:path'
import type { PortableLayout } from '../self-check/types'
import { portableProcessEnvironment, portableTemporaryRoot } from '../self-check/process-environment'
import { resolveSessionMaterialFile } from '../session-materials'
import { importGeneratedMedia } from './media-importer'
import type { PortableVideoProductionPlan } from './types'

interface SourceFile {
  readonly path: string
  readonly mimeType: string
}

export async function produceLongVideo(
  layout: PortableLayout,
  sessionId: string,
  target: string,
  plan: PortableVideoProductionPlan,
): Promise<void> {
  validatePlan(plan)
  const temporary = join(portableTemporaryRoot(layout), `video-${Date.now()}-${process.pid}`)
  await mkdir(temporary, { recursive: true })
  try {
    const local = await Promise.all(plan.visualMaterialIds.map(async (materialId) => {
      const item = await resolveSessionMaterialFile(layout, sessionId, materialId)
      return { path: item.path, mimeType: item.mimeType }
    }))
    const remote: SourceFile[] = []
    for (let index = 0; index < plan.remoteClips.length; index += 1) {
      const path = join(temporary, `remote-${String(index + 1).padStart(2, '0')}.mp4`)
      await importGeneratedMedia(path, plan.remoteClips[index]!.sourceUrl, 'VIDEO')
      remote.push({ path, mimeType: 'video/mp4' })
    }
    const sources = [...local, ...remote]
    if (sources.length === 0) throw new Error('视频制作计划没有可用画面素材。')
    const segmentDuration = plan.targetDurationSeconds / sources.length
    const segments: string[] = []
    for (let index = 0; index < sources.length; index += 1) {
      const segment = join(temporary, `segment-${String(index + 1).padStart(2, '0')}.mp4`)
      await normalizeSource(layout, sources[index]!, segment, segmentDuration, plan)
      segments.push(segment)
    }
    const concatFile = join(temporary, 'concat.txt')
    await writeFile(concatFile, segments.map((path) => `file '${path.replaceAll("'", "'\\''")}'`).join('\n'), 'utf8')
    const silent = join(temporary, 'silent.mp4')
    await run(layout, ffmpeg(layout), [
      '-hide_banner', '-loglevel', 'error', '-y', '-f', 'concat', '-safe', '0',
      '-i', concatFile, '-t', String(plan.targetDurationSeconds), '-c', 'copy', silent,
    ], 30 * 60_000)
    const audio = await audioSource(layout, sessionId, plan, sources)
    if (audio) {
      const fadeOut = Math.max(0, plan.targetDurationSeconds - 0.8)
      await run(layout, ffmpeg(layout), [
        '-hide_banner', '-loglevel', 'error', '-y', '-i', silent,
        '-stream_loop', '-1', '-i', audio, '-t', String(plan.targetDurationSeconds),
        '-map', '0:v:0', '-map', '1:a:0?', '-c:v', 'copy', '-c:a', 'aac', '-b:a', '192k',
        '-af', `loudnorm=I=-16:LRA=11:TP=-1.5,afade=t=in:st=0:d=0.5,afade=t=out:st=${fadeOut}:d=0.8`,
        '-movflags', '+faststart', target,
      ], 30 * 60_000)
    } else {
      await run(layout, ffmpeg(layout), [
        '-hide_banner', '-loglevel', 'error', '-y', '-i', silent,
        '-t', String(plan.targetDurationSeconds), '-c', 'copy', '-movflags', '+faststart', target,
      ], 30 * 60_000)
    }
    await verifyOutput(layout, target, plan.targetDurationSeconds)
  } catch (error) {
    await rm(target, { force: true }).catch(() => undefined)
    throw error
  } finally {
    await rm(temporary, { recursive: true, force: true }).catch(() => undefined)
  }
}

async function normalizeSource(
  layout: PortableLayout,
  source: SourceFile,
  target: string,
  duration: number,
  plan: PortableVideoProductionPlan,
): Promise<void> {
  const frames = Math.max(1, Math.ceil(duration * plan.frameRate))
  const common = `scale=${plan.width}:${plan.height}:force_original_aspect_ratio=decrease,`
    + `pad=${plan.width}:${plan.height}:(ow-iw)/2:(oh-ih)/2,setsar=1,`
  const fadeOut = Math.max(0, duration - 0.25)
  const filter = source.mimeType.startsWith('image/')
    ? `${common}zoompan=z='min(zoom+0.0006,1.06)':d=${frames}:s=${plan.width}x${plan.height}:fps=${plan.frameRate},format=yuv420p,fade=t=in:st=0:d=0.2,fade=t=out:st=${fadeOut}:d=0.25`
    : `${common}fps=${plan.frameRate},format=yuv420p,fade=t=in:st=0:d=0.2,fade=t=out:st=${fadeOut}:d=0.25`
  const input = source.mimeType.startsWith('image/')
    ? ['-loop', '1', '-i', source.path]
    : ['-i', source.path]
  await run(layout, ffmpeg(layout), [
    '-hide_banner', '-loglevel', 'error', '-y', ...input, '-t', duration.toFixed(3),
    '-vf', filter, '-an', '-c:v', 'libopenh264', '-b:v', '8M',
    '-pix_fmt', 'yuv420p', '-r', String(plan.frameRate), target,
  ], 30 * 60_000)
}

async function audioSource(
  layout: PortableLayout,
  sessionId: string,
  plan: PortableVideoProductionPlan,
  sources: readonly SourceFile[],
): Promise<string | null> {
  if (plan.audioMaterialIds.length > 0) {
    return (await resolveSessionMaterialFile(layout, sessionId, plan.audioMaterialIds[0]!)).path
  }
  return sources.find((item) => item.mimeType.startsWith('video/'))?.path ?? null
}

async function verifyOutput(layout: PortableLayout, target: string, expectedSeconds: number): Promise<void> {
  const output = await run(layout, ffprobe(layout), [
    '-v', 'error', '-select_streams', 'v:0', '-show_entries',
    'stream=codec_name,width,height:format=duration', '-of', 'json', target,
  ], 30_000)
  const parsed: unknown = JSON.parse(output)
  if (!isProbeResult(parsed) || parsed.streams.length === 0) throw new Error('成片缺少可播放的视频流。')
  const duration = Number(parsed.format.duration)
  if (!Number.isFinite(duration) || Math.abs(duration - expectedSeconds) > 0.15) {
    throw new Error(`成片时长核验失败：期望 ${expectedSeconds} 秒，实际 ${duration || 0} 秒。`)
  }
}

function isProbeResult(value: unknown): value is { readonly streams: readonly object[]; readonly format: { readonly duration: string } } {
  if (typeof value !== 'object' || value === null) return false
  const source = value as { readonly streams?: unknown; readonly format?: unknown }
  if (!Array.isArray(source.streams) || typeof source.format !== 'object' || source.format === null) return false
  return typeof (source.format as { readonly duration?: unknown }).duration === 'string'
}

function validatePlan(plan: PortableVideoProductionPlan): void {
  if (!Number.isInteger(plan.targetDurationSeconds) || plan.targetDurationSeconds < 5
    || plan.targetDurationSeconds > 60 || ![24, 25, 30].includes(plan.frameRate)
    || plan.width < 320 || plan.width > 3840 || plan.height < 320 || plan.height > 3840
    || plan.visualMaterialIds.length > 12 || plan.audioMaterialIds.length > 12
    || plan.remoteClips.length > 12) throw new Error('长视频制作计划参数无效。')
}

function ffmpeg(layout: PortableLayout): string { return join(layout.tools, 'ffmpeg', 'bin', 'ffmpeg.exe') }
function ffprobe(layout: PortableLayout): string { return join(layout.tools, 'ffmpeg', 'bin', 'ffprobe.exe') }

function run(
  layout: PortableLayout,
  executable: string,
  args: readonly string[],
  timeout: number,
): Promise<string> {
  return new Promise((resolveResult, reject) => execFile(executable, [...args], {
    cwd: layout.root, env: portableProcessEnvironment(layout), windowsHide: true,
    timeout, maxBuffer: 4 * 1024 * 1024,
  }, (error, stdout, stderr) => {
    if (error) reject(new Error((stderr || error.message).trim().slice(0, 500)))
    else resolveResult(stdout)
  }))
}
