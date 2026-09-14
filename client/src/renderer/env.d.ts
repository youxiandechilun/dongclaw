/// <reference types="vite/client" />

import type { DongclawDesktopApi } from '../electron/preload'

declare global {
  interface Window {
    /** 浏览器里跑开发服务器时没有这个桥，界面必须处理缺失情况。 */
    dongclawDesktop?: DongclawDesktopApi
  }
  /** 构建期注入的客户端版本号，来自 package.json。 */
  const __DC_CLIENT_VERSION__: string
}

export {}

