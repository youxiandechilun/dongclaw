/**
 * 服务端下发文档 HTML 的白名单清洗。
 *
 * 协议正文来自服务端，但仍按不可信内容处理：只保留排版标签与安全链接，
 * 丢弃脚本、内联事件、样式与非 http(s) 协议的地址。清洗结果只用于阅读展示。
 */

/** 允许的排版标签，故意保持很窄的范围。 */
const ALLOWED_TAGS: ReadonlySet<string> = new Set([
  'A',
  'ARTICLE',
  'B',
  'BLOCKQUOTE',
  'BR',
  'CODE',
  'DD',
  'DIV',
  'DL',
  'DT',
  'EM',
  'H1',
  'H2',
  'H3',
  'H4',
  'H5',
  'H6',
  'HR',
  'I',
  'LI',
  'OL',
  'P',
  'PRE',
  'SECTION',
  'SPAN',
  'STRONG',
  'SUB',
  'SUP',
  'TABLE',
  'TBODY',
  'TD',
  'TH',
  'THEAD',
  'TR',
  'UL',
])

/** 每个标签允许保留的属性，其余一律删除。 */
const ALLOWED_ATTRIBUTES: Readonly<Record<string, readonly string[]>> = {
  A: ['href'],
  TD: ['colspan', 'rowspan'],
  TH: ['colspan', 'rowspan'],
}

function isSafeHref(value: string): boolean {
  const trimmed = value.trim().toLowerCase()
  return trimmed.startsWith('https://') || trimmed.startsWith('http://') || trimmed.startsWith('mailto:')
}

function scrubElement(element: Element): void {
  for (const attribute of [...element.attributes]) {
    const name = attribute.name.toLowerCase()
    const allowed = ALLOWED_ATTRIBUTES[element.tagName] ?? []
    if (!allowed.includes(name)) {
      element.removeAttribute(attribute.name)
      continue
    }
    if (name === 'href' && !isSafeHref(attribute.value)) {
      element.removeAttribute(attribute.name)
    }
  }

  if (element.tagName === 'A' && element.hasAttribute('href')) {
    element.setAttribute('target', '_blank')
    element.setAttribute('rel', 'noreferrer noopener')
  }
}

/**
 * 清洗文档 HTML，返回可安全交给 v-html 的字符串。
 * 不在白名单里的标签会被替换成它的文本内容，避免整段内容凭空消失。
 */
export function sanitizeDocumentHtml(html: string): string {
  const parsed = new DOMParser().parseFromString(html, 'text/html')

  for (const node of [...parsed.body.querySelectorAll('script, style, iframe, object, embed, link, meta')]) {
    node.remove()
  }

  /* 从后往前展开非白名单标签，避免遍历中改动结构导致漏检。 */
  for (const element of [...parsed.body.querySelectorAll('*')].reverse()) {
    if (!ALLOWED_TAGS.has(element.tagName)) {
      element.replaceWith(...element.childNodes)
      continue
    }
    scrubElement(element)
  }

  return parsed.body.innerHTML
}
