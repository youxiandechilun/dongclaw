/* avatar 域真实接口：服务端头像库与 AI 候选头像。 */

import type { AvatarCandidateRequest, AvatarCandidateSet, AvatarLibrary } from '../contract/settings'
import { avatarEndpoints } from '../endpoints'
import { request } from '../core/http'
import { resolveApiResourceUrl } from '../core/http'

/** 头像库分组与排序由服务端下发，客户端不写死头像资源。 */
export const getAvatarLibrary = (cachedLibraryVersion?: string): Promise<AvatarLibrary> =>
  request<AvatarLibrary>(avatarEndpoints.library, { query: { knownVersion: cachedLibraryVersion } })
    .then((library) => ({
      ...library,
      resources: library.resources.map((resource) => ({
        ...resource,
        url: resolveApiResourceUrl(resource.url) ?? resource.url,
      })),
    }))

export const generateAvatarCandidates = (body: AvatarCandidateRequest): Promise<AvatarCandidateSet> =>
  request<AvatarCandidateSet, AvatarCandidateRequest>(avatarEndpoints.candidates, { method: 'POST', body })

export const regenerateAvatarCandidates = (body: AvatarCandidateRequest): Promise<AvatarCandidateSet> =>
  request<AvatarCandidateSet, AvatarCandidateRequest>(avatarEndpoints.regenerate, { method: 'POST', body })
