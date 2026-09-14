/*
 * 传输层与会话状态之间的单向桥。
 *
 * 目的是让 http.ts 能取到访问令牌并在 401 时触发登出，而不直接依赖 Pinia，
 * 避免 store 与 api 循环引用。令牌只保存在运行内存里，不写入
 * localStorage、sessionStorage 或 Cookie，刷新即失效。
 */

type TokenReader = () => string | null
type UnauthorizedHandler = () => void

let readAccessToken: TokenReader = () => null
let handleUnauthorized: UnauthorizedHandler = () => {}

export function registerSessionBridge(options: {
  readonly readAccessToken: TokenReader
  readonly onUnauthorized: UnauthorizedHandler
}): void {
  readAccessToken = options.readAccessToken
  handleUnauthorized = options.onUnauthorized
}

export function currentAccessToken(): string | null {
  return readAccessToken()
}

export function notifyUnauthorized(): void {
  handleUnauthorized()
}
