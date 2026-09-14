import type { Identifier, IsoDateTime } from './common'

/** 启动自检项，产品第 8 章七项。项目清单由后端返回，客户端不写死结论。 */
export type SelfCheckItemKey =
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
  | 'NETWORK_SERVICE'

export type SelfCheckState = 'PENDING' | 'RUNNING' | 'PASSED' | 'WARNING' | 'FAILED' | 'SKIPPED'

export interface SelfCheckItem {
  readonly key: SelfCheckItemKey
  readonly label: string
  readonly state: SelfCheckState
  /** 面向普通用户的一行结论。 */
  readonly summary: string | null
  /** 技术细节，只在详细诊断中展示。 */
  readonly technicalDetail: string | null
  readonly suggestedActions: readonly string[]
}

export interface CapabilityFlag {
  readonly key: string
  readonly label: string
  readonly available: boolean
}

export interface SelfCheckReport {
  readonly checkedAt: IsoDateTime
  readonly items: readonly SelfCheckItem[]
  readonly capabilities: readonly CapabilityFlag[]
  readonly allPassed: boolean
  /** 可复制的诊断文本，由后端汇总。 */
  readonly diagnosticText: string
}

export interface SelfCheckReportRequest {
  /** 当前运行盘的真实卷指纹；服务端只比较摘要，不保存原始硬件信息。 */
  readonly deviceFingerprint: string | null
  /** 客户端本地检测到的项目结果上报，第一项必须是 license.key 授权文件检测。 */
  readonly localResults: readonly {
    readonly key: SelfCheckItemKey
    readonly state: SelfCheckState
    readonly technicalDetail: string | null
  }[]
}

export type ClientReleaseState = 'UP_TO_DATE' | 'UPDATE_AVAILABLE' | 'FORCED_UPDATE'

export interface ClientVersionCheck {
  readonly currentVersion: string
  readonly state: ClientReleaseState
  readonly latestVersion: string | null
  readonly changelog: readonly string[]
  readonly downloadUrl: string | null
  readonly componentVersions: readonly { readonly name: string; readonly version: string }[]
}

export interface Announcement {
  readonly announcementId: Identifier
  readonly title: string
  readonly body: string
  readonly publishedAt: IsoDateTime
}
