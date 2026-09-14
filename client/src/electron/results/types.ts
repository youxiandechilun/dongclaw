export type PortableResultKind = 'WORD' | 'EXCEL' | 'PPT' | 'PDF' | 'IMAGE' | 'VIDEO' | 'CODE' | 'OTHER'

export interface PortableResultFile {
  readonly fileId: string
  readonly fileName: string
  readonly fileKind: PortableResultKind
  readonly sizeBytes: string
  readonly thumbnailUrl: string | null
  readonly assistantId: string
  readonly assistantKind: 'OFFICIAL' | 'CUSTOM'
  readonly assistantName: string
  readonly assistantAvatarUrl: string | null
  readonly sessionId: string
  readonly sessionTitle: string
  readonly taskId: string
  readonly consumedPoints: string | null
  readonly localPath: string
  readonly durationSeconds: number | null
  readonly createdAt: string
}

export interface PortableResultQuery {
  readonly pageNo: number
  readonly pageSize: number
  readonly keyword?: string
  readonly fileKind?: PortableResultKind
  readonly assistantId?: string
  readonly sessionId?: string
  readonly createdFrom?: string
  readonly createdTo?: string
  readonly sortBy?: 'CREATED_AT' | 'FILE_NAME' | 'SIZE'
  readonly sortDirection?: 'ASC' | 'DESC'
}

export interface PortableResultPage {
  readonly items: readonly PortableResultFile[]
  readonly pageNo: number
  readonly pageSize: number
  readonly total: string
  readonly totalPages: number
}

export interface PortableResultPreview {
  readonly fileId: string
  readonly pageCount: number
  readonly pageImageUrls: readonly string[]
  readonly textContent: string | null
  readonly officePreview: PortableOfficePreview | null
}

export interface PortableWordParagraph {
  readonly type: 'PARAGRAPH'
  readonly text: string
  readonly style: string
}

export interface PortableWordTable {
  readonly type: 'TABLE'
  readonly rows: readonly (readonly string[])[]
}

export type PortableWordBlock = PortableWordParagraph | PortableWordTable

export interface PortableWordPreview {
  readonly kind: 'WORD'
  readonly blocks: readonly PortableWordBlock[]
  readonly truncated: boolean
}

export interface PortableWorkbookSheet {
  readonly name: string
  readonly rows: readonly (readonly string[])[]
  readonly truncated: boolean
}

export interface PortableWorkbookPreview {
  readonly kind: 'EXCEL'
  readonly sheets: readonly PortableWorkbookSheet[]
  readonly truncated: boolean
}

export interface PortablePresentationSlide {
  readonly title: string
  readonly lines: readonly string[]
}

export interface PortablePresentationPreview {
  readonly kind: 'PPT'
  readonly slides: readonly PortablePresentationSlide[]
  readonly truncated: boolean
}

export type PortableOfficePreview =
  | PortableWordPreview
  | PortableWorkbookPreview
  | PortablePresentationPreview

export interface PortableResultOrigin {
  readonly taskId: string
  readonly sessionId: string
  readonly sessionTitle: string
  readonly assistantId: string
  readonly assistantKind: 'OFFICIAL' | 'CUSTOM'
  readonly assistantName: string
  readonly assistantAvatarUrl: string | null
}

export interface PortableArtifactRequest extends PortableResultOrigin {
  readonly fileName: string
  readonly content: string
}

export interface PortableMediaImportRequest extends PortableResultOrigin {
  readonly fileName: string
  readonly sourceUrl: string
  readonly fileKind: 'IMAGE' | 'VIDEO'
  readonly durationSeconds: number | null
}

export interface PortableVideoProductionPlan {
  readonly targetDurationSeconds: number
  readonly width: number
  readonly height: number
  readonly frameRate: number
  readonly visualMaterialIds: readonly string[]
  readonly audioMaterialIds: readonly string[]
  readonly remoteClips: readonly {
    readonly sourceUrl: string
    readonly durationSeconds: number
  }[]
}

export interface PortableVideoProductionRequest extends PortableResultOrigin {
  readonly fileName: string
  readonly plan: PortableVideoProductionPlan
}
