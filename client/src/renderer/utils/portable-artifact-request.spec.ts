import { describe, expect, it } from 'vitest'
import { requestsPortableArtifact } from './portable-artifact-request'

describe('成果交付请求识别', () => {
  it('识别明确的文件创建请求', () => {
    expect(requestsPortableArtifact('可以给我创建一个 Word 文档吗？')).toBe(true)
    expect(requestsPortableArtifact('把这些数据整理成 Excel 表格')).toBe(true)
    expect(requestsPortableArtifact('做一个 PDF 给我')).toBe(true)
    expect(requestsPortableArtifact('导出为 Markdown 文档')).toBe(true)
    expect(requestsPortableArtifact('创建一个 app.py，写入可运行代码')).toBe(true)
    expect(requestsPortableArtifact('生成 config.yaml 配置文件')).toBe(true)
    expect(requestsPortableArtifact('创建 TypeScript 代码文件')).toBe(true)
    expect(requestsPortableArtifact('做一个 PowerShell 脚本')).toBe(true)
  })

  it('普通聊天或只提到文件时不进入隐藏动作规划', () => {
    expect(requestsPortableArtifact('你好')).toBe(false)
    expect(requestsPortableArtifact('帮我分析这份 PDF 的内容')).toBe(false)
  })
})
