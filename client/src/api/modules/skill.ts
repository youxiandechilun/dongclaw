/* skill 域真实接口：Skill 大厅与安装管理。 */

import type { PageResult } from '../contract/common'
import type {
  InstallSkillRequest,
  InstallTargetCheckRequest,
  InstallTargetCheckResult,
  InstalledSkillGroup,
  SkillCategoryCatalog,
  SkillDetail,
  SkillInstallPoll,
  SkillQuery,
  SkillSummary,
  SkillInstallTarget,
  ToggleSkillRequest,
  UninstallSkillRequest,
  UpdateSkillRequest,
} from '../contract/skill'
import { skillEndpoints } from '../endpoints'
import { request } from '../core/http'

export const getSkillCategories = (): Promise<SkillCategoryCatalog> =>
  request<SkillCategoryCatalog>(skillEndpoints.categories)

export const getSkills = (query: SkillQuery): Promise<PageResult<SkillSummary>> =>
  request<PageResult<SkillSummary>>(skillEndpoints.list, {
    query: {
      pageNo: query.pageNo,
      pageSize: query.pageSize,
      keyword: query.keyword,
      categoryId: query.categoryId,
      pricing: query.pricing,
      compatibleOnly: query.compatibleOnly,
    },
  })

export const getSkillDetail = (skillId: string): Promise<SkillDetail> =>
  request<SkillDetail>(skillEndpoints.detail(skillId))

/**
 * 安装目标列表同时包含启用中的官方 dong虾与当前用户的自定义 dong虾。
 */
export const getInstallTargets = (skillId: string): Promise<readonly SkillInstallTarget[]> =>
  request<readonly SkillInstallTarget[]>(skillEndpoints.installTargets, { query: { skillId } })

export const checkInstallTargets = (body: InstallTargetCheckRequest): Promise<InstallTargetCheckResult> =>
  request<InstallTargetCheckResult, InstallTargetCheckRequest>(skillEndpoints.installCheck, {
    method: 'POST',
    body,
  })

export const installSkill = (
  body: InstallSkillRequest,
  idempotencyKey: string,
): Promise<{ readonly installationId: string }> =>
  request<{ readonly installationId: string }, InstallSkillRequest>(skillEndpoints.install, {
    method: 'POST',
    body,
    idempotencyKey,
  })

/** 安装进度轮询，配合 subscribeLive 使用。 */
export const getInstallProgress = (installationId: string, signal?: AbortSignal): Promise<SkillInstallPoll> =>
  request<SkillInstallPoll>(skillEndpoints.installProgress(installationId), { signal })

export const cancelInstall = (installationId: string): Promise<void> =>
  request<void>(skillEndpoints.cancelInstall(installationId), { method: 'POST' })

/** 已安装列表按官方或自定义助手分组，一只助手可包含多个 Skill。 */
export const getInstalledSkills = (): Promise<readonly InstalledSkillGroup[]> =>
  request<readonly InstalledSkillGroup[]>(skillEndpoints.installed)

export const toggleInstalledSkill = (body: ToggleSkillRequest): Promise<void> =>
  request<void, ToggleSkillRequest>(skillEndpoints.toggle(body.installationId), { method: 'PATCH', body })

export const updateInstalledSkill = (body: UpdateSkillRequest, idempotencyKey: string): Promise<void> =>
  request<void, UpdateSkillRequest>(skillEndpoints.update(body.installationId), {
    method: 'POST',
    body,
    idempotencyKey,
  })

export const updateAllSkills = (idempotencyKey: string): Promise<void> =>
  request<void>(skillEndpoints.updateAll, { method: 'POST', idempotencyKey })

/** 卸载不删除历史会话与已生成成果。 */
export const uninstallSkill = (body: UninstallSkillRequest): Promise<void> =>
  request<void>(skillEndpoints.uninstall(body.installationId), { method: 'DELETE' })

export const checkSkillUpdates = (): Promise<{ readonly updatableCount: number }> =>
  request<{ readonly updatableCount: number }>(skillEndpoints.updateCheck)
