export type LocalCheckKey =
  | 'DEVICE_AUTHORIZATION'
  | 'PORTABLE_ROOT'
  | 'WORKSPACE_WRITABLE'
  | 'RESULT_STORAGE'
  | 'FREE_SPACE'
  | 'CLIENT_COMPONENTS'
  | 'FILE_INTEGRITY'
  | 'PYTHON_RUNTIME'
  | 'RIPGREP'
  | 'OFFICE_PYTHON_PACKAGES'
  | 'MEDIA_TOOLS'
  | 'TOOL_INTEGRITY'

export type LocalCheckState = 'PASSED' | 'WARNING' | 'FAILED' | 'SKIPPED'

export interface LocalCheckResult {
  readonly key: LocalCheckKey
  readonly state: LocalCheckState
  readonly technicalDetail: string | null
}

export interface PortableAuthorizationStatus {
  readonly authorized: boolean
  readonly licenseId: string | null
  readonly issuedAt: string | null
  readonly portableRoot: string
  readonly volumeFingerprint: string | null
  readonly totalBytes: string
  readonly freeBytes: string
  readonly checkedAt: string
  readonly failureReason: string | null
}

export interface PortableLayout {
  readonly root: string
  readonly data: string
  readonly workspaces: string
  readonly resources: string
  readonly tools: string
}
