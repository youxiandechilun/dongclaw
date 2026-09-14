import type { Identifier, IsoDateTime, LongInteger, PointAmount } from './common'
import type { AssistantKind } from './session'

export type ResultFileKind = 'WORD' | 'EXCEL' | 'PPT' | 'PDF' | 'IMAGE' | 'VIDEO' | 'CODE' | 'OTHER'

/** 会话资料，属于当前会话，切换会话必须清空，不跨会话共享。 */
export interface SessionMaterial {
  readonly materialId: Identifier
  readonly sessionId: Identifier
  readonly fileName: string
  readonly fileKind: ResultFileKind
  readonly sizeBytes: LongInteger
  readonly thumbnailUrl: string | null
  readonly parseState: 'UPLOADING' | 'PARSING' | 'READY' | 'FAILED'
  readonly progressPercent: number | null
  readonly failureReason: string | null
  readonly createdAt: IsoDateTime
}

export interface ResultFile {
  readonly fileId: Identifier
  readonly fileName: string
  readonly fileKind: ResultFileKind
  readonly sizeBytes: LongInteger
  readonly thumbnailUrl: string | null
  readonly assistantId: Identifier
  readonly assistantKind: AssistantKind
  readonly assistantName: string
  readonly assistantAvatarUrl: string | null
  readonly sessionId: Identifier
  readonly sessionTitle: string
  readonly taskId: Identifier
  readonly consumedPoints: PointAmount | null
  /** U 盘上的绝对路径，用于打开所在目录。 */
  readonly localPath: string
  readonly durationSeconds: number | null
  readonly createdAt: IsoDateTime
}

export interface ResultQuery {
  readonly pageNo: number
  readonly pageSize: number
  readonly keyword?: string
  readonly fileKind?: ResultFileKind
  readonly assistantId?: Identifier
  readonly sessionId?: Identifier
  readonly createdFrom?: IsoDateTime
  readonly createdTo?: IsoDateTime
  readonly sortBy?: 'CREATED_AT' | 'FILE_NAME' | 'SIZE'
  readonly sortDirection?: 'ASC' | 'DESC'
}

/** U 盘本地预览。文本直接返回，图片或分页预览使用受控 data URL。 */
export interface ResultPreview {
  readonly fileId: Identifier
  readonly pageCount: number
  readonly pageImageUrls: readonly string[]
  readonly textContent: string | null
  readonly officePreview: OfficePreview | null
}

export interface WordParagraphPreview {
  readonly type: 'PARAGRAPH'
  readonly text: string
  readonly style: string
}

export interface WordTablePreview {
  readonly type: 'TABLE'
  readonly rows: readonly (readonly string[])[]
}

export interface WordPreview {
  readonly kind: 'WORD'
  readonly blocks: readonly (WordParagraphPreview | WordTablePreview)[]
  readonly truncated: boolean
}

export interface WorkbookSheetPreview {
  readonly name: string
  readonly rows: readonly (readonly string[])[]
  readonly truncated: boolean
}

export interface WorkbookPreview {
  readonly kind: 'EXCEL'
  readonly sheets: readonly WorkbookSheetPreview[]
  readonly truncated: boolean
}

export interface PresentationSlidePreview {
  readonly title: string
  readonly lines: readonly string[]
}

export interface PresentationPreview {
  readonly kind: 'PPT'
  readonly slides: readonly PresentationSlidePreview[]
  readonly truncated: boolean
}

export type OfficePreview = WordPreview | WorkbookPreview | PresentationPreview

export interface UploadMaterialResult {
  readonly material: SessionMaterial
}

export interface ReferenceResultRequest {
  readonly fileId: Identifier
  readonly targetSessionId: Identifier
  /** 用户已确认该操作会打通会话隔离。 */
  readonly isolationBreachAcknowledged: boolean
  readonly suppressFuturePrompt: boolean
}

export interface DeleteResultRequest {
  readonly fileId: Identifier
}

export interface DeleteMaterialRequest {
  readonly materialId: Identifier
}
