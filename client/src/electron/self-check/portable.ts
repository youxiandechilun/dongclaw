import type { App } from 'electron'
import { createHash } from 'node:crypto'
import { execFile } from 'node:child_process'
import { mkdir } from 'node:fs/promises'
import { dirname, isAbsolute, join, parse, resolve } from 'node:path'
import { portableProcessEnvironment, portableTemporaryRoot } from './process-environment'
import type { PortableLayout } from './types'

export function resolvePortableLayout(app: App): PortableLayout {
  const configured = process.env.DONGCLAW_PORTABLE_ROOT?.trim()
  const portableExecutableDirectory = process.env.PORTABLE_EXECUTABLE_DIR?.trim()
  const root = configured && isAbsolute(configured)
    ? resolve(configured)
    : app.isPackaged && portableExecutableDirectory && isAbsolute(portableExecutableDirectory)
      ? resolve(portableExecutableDirectory)
      : app.isPackaged ? dirname(process.execPath) : join(app.getAppPath(), '.portable-dev')
  const resources = app.isPackaged ? process.resourcesPath : join(app.getAppPath(), 'runtime')
  const data = join(root, 'dongclaw-data')
  return {
    root,
    data,
    workspaces: join(data, 'workspaces'),
    resources,
    tools: app.isPackaged ? join(root, 'tools') : join(app.getAppPath(), 'runtime', 'tools'),
  }
}

const VOLUME_IDENTITY_SCRIPT = [
  'import ctypes, sys',
  'from ctypes import wintypes',
  'root = sys.argv[1]',
  'serial = wintypes.DWORD()',
  'maximum = wintypes.DWORD()',
  'flags = wintypes.DWORD()',
  'kernel32 = ctypes.WinDLL("kernel32", use_last_error=True)',
  'drive_type = int(kernel32.GetDriveTypeW(root))',
  'ok = kernel32.GetVolumeInformationW(root, None, 0, ctypes.byref(serial), ctypes.byref(maximum), ctypes.byref(flags), None, 0)',
  'if not ok or drive_type < 2: raise ctypes.WinError(ctypes.get_last_error())',
  'print(f"{drive_type}|{serial.value:08X}")',
].join('\n')

export function portableVolumeRoot(root: string): string | null {
  const driveRoot = parse(root).root
  return /^[A-Za-z]:\\$/.test(driveRoot) ? driveRoot.toUpperCase() : null
}

async function volumeIdentity(layout: PortableLayout): Promise<string | null> {
  if (process.platform !== 'win32') return Promise.resolve(null)
  const volumeRoot = portableVolumeRoot(layout.root)
  if (volumeRoot === null) return null
  await mkdir(portableTemporaryRoot(layout), { recursive: true })
  const executable = join(layout.tools, 'python', 'python.exe')
  return new Promise((resolveResult) => {
    execFile(executable, ['-I', '-B', '-c', VOLUME_IDENTITY_SCRIPT, volumeRoot], {
      cwd: layout.root,
      env: portableProcessEnvironment(layout),
      windowsHide: true,
      timeout: 10_000,
    }, (error, stdout) => {
      if (error) return resolveResult(null)
      const value = stdout.trim()
      resolveResult(/^\d+\|[0-9A-Fa-f]+$/.test(value) ? value.toUpperCase() : null)
    })
  })
}

export async function readPortableDeviceFingerprint(layout: PortableLayout): Promise<string | null> {
  const identity = await volumeIdentity(layout)
  return identity ? createHash('sha256').update(identity, 'utf8').digest('hex') : null
}
