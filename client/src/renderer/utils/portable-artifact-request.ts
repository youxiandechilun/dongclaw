const ARTIFACT_FORMAT = /(?:\bword\b|\.docx\b|\bpdf\b|\bexcel\b|\.xlsx\b|\bpptx?\b|\bmarkdown\b|\.(?:txt|md|csv|jsonl?|xml|ya?ml|toml|ini|conf|log|html?|css|scss|less|m?[cj]s|jsx|tsx?|vue|py|java|kt|kts|go|rs|c|h|cpp|hpp|cs|php|rb|swift|sql|sh|bash|ps1|bat|cmd)\b|文档|表格|演示文稿|幻灯片|代码文件|配置文件|网页文件|脚本)/i
const DELIVERY_ACTION = /(?:创建|生成|制作|导出|写一份|写一个|保存|交付|整理成|转换成|做一份|做一个|做个|给我一份|需要一份|要一份)/

/** 只有明确要求文件交付时才进入隐藏的本地动作规划，普通聊天继续走直接 SSE。 */
export function requestsPortableArtifact(content: string): boolean {
  return ARTIFACT_FORMAT.test(content) && DELIVERY_ACTION.test(content)
}
