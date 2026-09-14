<script setup lang="ts">
/**
 * 已安装 Skill，按用户自定义 dong虾分组。启用开关、更新、卸载都是真实请求。
 * 目标接口 GET /api/client/v1/skills/installed
 */
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { InstalledSkillGroup } from '../../../api/contract/skill'
import { apiErrorMessage } from '../../../api/core/errors'
import { skillEndpoints } from '../../../api/endpoints'
import {
  getInstalledSkills,
  toggleInstalledSkill,
  updateAllSkills,
  updateInstalledSkill,
} from '../../../api/modules/skill'
import AssistantAvatar from '../../components/shared/AssistantAvatar.vue'
import SkillIcon from '../../components/skill/SkillIcon.vue'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatDateTime } from '../../utils/format'
import { newIdempotencyKey } from '../../utils/idempotency'

const router = useRouter()

const groups = ref<readonly InstalledSkillGroup[]>([])
const loading = ref(true)
const loadError = ref<string | null>(null)
const busyId = ref<string | null>(null)
const actionError = ref<string | null>(null)
const updatingAll = ref(false)

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  try {
    groups.value = await getInstalledSkills()
  } catch (error) {
    groups.value = []
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function toggle(installationId: string, enabled: boolean): Promise<void> {
  busyId.value = installationId
  actionError.value = null
  try {
    await toggleInstalledSkill({ installationId, enabled })
    await load()
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  } finally {
    busyId.value = null
  }
}

async function update(installationId: string): Promise<void> {
  busyId.value = installationId
  actionError.value = null
  try {
    await updateInstalledSkill({ installationId }, newIdempotencyKey())
    await load()
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  } finally {
    busyId.value = null
  }
}

async function updateAll(): Promise<void> {
  updatingAll.value = true
  actionError.value = null
  try {
    await updateAllSkills(newIdempotencyKey())
    await load()
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  } finally {
    updatingAll.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <div class="installed">
    <PageHeader title="已安装 Skill" description="按自定义 dong虾分别管理安装状态">
      <template #actions>
        <button class="dc-button dc-button--text" type="button" @click="router.push({ name: 'skill-market' })">
          去市场
        </button>
        <button class="dc-button dc-button--outlined" type="button" :disabled="updatingAll" @click="updateAll">
          <span v-if="updatingAll" class="dc-spinner" aria-hidden="true" />
          全部更新
        </button>
      </template>
    </PageHeader>

    <div class="installed__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="skillEndpoints.installed" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="loadError" state="error" :message="loadError" @retry="load" />
      <RequestState
        v-else-if="groups.length === 0"
        state="empty"
        empty-title="还没有安装 Skill"
        empty-description="去市场挑一个装到你的 dong虾 上。"
      />

      <template v-else>
        <section v-for="group in groups" :key="group.assistantId" class="dc-stack">
          <div class="dc-row">
            <AssistantAvatar :url="group.assistantAvatarUrl" :name="group.assistantName" :size="28" />
            <h2 class="dc-section-label">{{ group.assistantName }}</h2>
          </div>

          <ul class="installed__list">
            <li v-for="skill in group.skills" :key="skill.installationId" class="installed__row">
              <SkillIcon :icon-url="skill.iconUrl" :name="skill.name" :size="34" />

              <span class="installed__meta">
                <span class="installed__name">{{ skill.name }}</span>
                <span class="dc-hint">{{ skill.capabilitySummary }}</span>
                <span class="dc-hint">
                  v{{ skill.version }}
                  <template v-if="skill.latestVersion"> · 最新 v{{ skill.latestVersion }}</template>
                  · 安装于 {{ formatDateTime(skill.installedAt) }}
                </span>
                <span v-if="skill.conflicted" class="dc-hint dc-hint--clay">
                  {{ skill.conflictReason ?? '与其他已安装 Skill 冲突。' }}
                </span>
              </span>

              <label class="dc-check installed__toggle">
                <input
                  type="checkbox"
                  :checked="skill.enabled"
                  :disabled="busyId === skill.installationId"
                  @change="toggle(skill.installationId, !skill.enabled)"
                />
                <span class="dc-hint">{{ skill.enabled ? '已启用' : '已停用' }}</span>
              </label>

              <button
                v-if="skill.latestVersion && skill.latestVersion !== skill.version"
                class="dc-button dc-button--text"
                type="button"
                :disabled="busyId === skill.installationId"
                @click="update(skill.installationId)"
              >
                更新
              </button>
              <button
                class="dc-button dc-button--text"
                type="button"
                @click="router.push({ name: 'skill-uninstall', params: { installationId: skill.installationId } })"
              >
                卸载
              </button>
            </li>
          </ul>
        </section>

        <p v-if="actionError" class="dc-hint dc-hint--danger">{{ actionError }}</p>
      </template>
    </div>
  </div>
</template>

<style scoped>
.installed {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr);
}

.installed__body {
  display: grid;
  align-content: start;
  gap: var(--dc-space-5);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.installed__list {
  display: grid;
  gap: var(--dc-space-2);
}

.installed__row {
  display: flex;
  align-items: center;
  gap: var(--dc-space-3);
  padding: var(--dc-space-3);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius);
  background: var(--dc-surface);
}

.installed__meta {
  display: grid;
  min-width: 0;
  flex: 1;
  gap: 2px;
}

.installed__name {
  font-weight: 600;
}

.installed__toggle {
  flex: none;
}
</style>
