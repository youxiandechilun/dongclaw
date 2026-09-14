/* boot 域真实接口：启动自检与版本公告。 */

import type {
  Announcement,
  ClientVersionCheck,
  SelfCheckReport,
  SelfCheckReportRequest,
} from '../contract/boot'
import { bootEndpoints } from '../endpoints'
import { request } from '../core/http'

/** 本地自检结果上报，服务端校验授权与账户类项目后返回完整报告。 */
export const reportSelfCheck = (body: SelfCheckReportRequest): Promise<SelfCheckReport> =>
  request<SelfCheckReport, SelfCheckReportRequest>(bootEndpoints.selfCheck, { method: 'POST', body })

export const checkClientVersion = (): Promise<ClientVersionCheck> =>
  request<ClientVersionCheck>(bootEndpoints.versionCheck)

export const getAnnouncements = (): Promise<readonly Announcement[]> =>
  request<readonly Announcement[]>(bootEndpoints.announcements)
