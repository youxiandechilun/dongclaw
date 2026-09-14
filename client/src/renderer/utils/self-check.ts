import type { SelfCheckReport } from '../../api/contract/boot'
import { reportSelfCheck } from '../../api/modules/boot'

/** 启动页与设置页共用同一套本地采集和服务端汇总流程。 */
export async function collectSelfCheckReport(): Promise<SelfCheckReport> {
  const localResults = (await window.dongclawDesktop?.runLocalSelfCheck()) ?? []
  const deviceFingerprint = (await window.dongclawDesktop?.readDeviceFingerprint()) ?? null
  return reportSelfCheck({ localResults, deviceFingerprint })
}
