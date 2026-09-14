<script setup lang="ts">
/**
 * 选择安装目标（产品第 8 章）。
 *
 * 每次选择当前用户的一只自定义 dong虾作为安装目标。
 * 权限、依赖、冲突校验由服务端返回；校验不通过时不允许安装。
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { CircleCheck, CircleClose } from '@element-plus/icons-vue'
import type { InstallTargetCheckResult, SkillInstallTarget } from '../../../api/contract/skill'
import { apiErrorMessage } from '../../../api/core/errors'
import { skillEndpoints } from '../../../api/endpoints'
import { checkInstallTargets, getInstallTargets, installSkill } from '../../../api/modules/skill'
import AssistantAvatar from '../../components/shared/AssistantAvatar.vue'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { newIdempotencyKey } from '../../utils/idempotency'

const route = useRoute()
const router = useRouter()

const skillId = computed(() => String(route.params.skillId))
const targets = ref<readonly SkillInstallTarget[]>([])
const loading = ref(true)
const loadError = ref<string | null>(null)

const selectedId = ref<string | null>(null)
const check = ref<InstallTargetCheckResult | null>(null)
const checking = ref(false)
const installing = ref(false)
const actionError = ref<string | null>(null)
let loadRequestSequence = 0
let checkRequestSequence = 0

const canInstall = computed(
  () => selectedId.value !== null
    && check.value?.installable === true
    && !checking.value
    && !installing.value,
)

async function load(): Promise<void> {
  const requestSequence = ++loadRequestSequence
  loading.value = true
  loadError.value = null
  try {
    const result = await getInstallTargets(skillId.value)
    if (requestSequence === loadRequestSequence) targets.value = result
  } catch (error) {
    if (requestSequence === loadRequestSequence) {
      targets.value = []
      loadError.value = apiErrorMessage(error)
    }
  } finally {
    if (requestSequence === loadRequestSequence) loading.value = false
  }
}

function select(assistant: SkillInstallTarget): void {
  if (installing.value) return
  if (assistant.installState !== 'NOT_INSTALLED') return
  selectedId.value = assistant.assistantId
}

async function runCheck(): Promise<void> {
  const requestSequence = ++checkRequestSequence
  check.value = null
  if (selectedId.value === null) {
    checking.value = false
    return
  }
  const assistantIds = [selectedId.value]
  checking.value = true
  actionError.value = null
  try {
    const result = await checkInstallTargets({ skillId: skillId.value, assistantIds })
    if (requestSequence === checkRequestSequence) check.value = result
  } catch (error) {
    if (requestSequence === checkRequestSequence) actionError.value = apiErrorMessage(error)
  } finally {
    if (requestSequence === checkRequestSequence) checking.value = false
  }
}

async function install(): Promise<void> {
  if (!canInstall.value) return
  installing.value = true
  actionError.value = null
  const assistantIds = selectedId.value === null ? [] : [selectedId.value]
  try {
    const progress = await installSkill(
      { skillId: skillId.value, assistantIds },
      newIdempotencyKey(),
    )
    void router.replace({
      name: 'skill-install-progress',
      params: { installationId: progress.installationId },
    })
  } catch (error) {
    actionError.value = apiErrorMessage(error)
  } finally {
    installing.value = false
  }
}

watch(selectedId, () => void runCheck())
watch(skillId, () => {
  checkRequestSequence += 1
  selectedId.value = null
  check.value = null
  actionError.value = null
  void load()
})
onMounted(() => void load())
</script>

<template>
  <div class="target">
    <PageHeader title="选择一只自定义 dong虾" description="安装状态按每只自定义 dong虾分别记录，官方 dong虾不接受大厅 Skill" />

    <div class="target__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="skillEndpoints.installTargets" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="loadError" state="error" :message="loadError" @retry="load" />
      <RequestState
        v-else-if="targets.length === 0"
        state="empty"
        empty-title="还没有自定义 dong虾"
        empty-description="请先创建一只自定义 dong虾，再回来安装这个 Skill。"
      />

      <template v-else>
        <ul class="target__list">
          <li v-for="assistant in targets" :key="assistant.assistantId">
            <label
              class="target__row"
              :class="{
                'target__row--active': selectedId === assistant.assistantId,
                'target__row--unavailable': assistant.installState !== 'NOT_INSTALLED',
              }"
            >
              <input
                type="radio"
                name="skill-install-target"
                :checked="selectedId === assistant.assistantId"
                :disabled="installing || assistant.installState !== 'NOT_INSTALLED'"
                @change="select(assistant)"
              />
              <AssistantAvatar :url="assistant.avatarUrl" :name="assistant.name" :size="32" />
              <span class="target__meta">
                <span class="target__name">
                  {{ assistant.name }}
                  <span
                    class="dc-chip"
                    :class="assistant.installState === 'UPDATABLE' ? 'dc-chip--clay' : assistant.installState === 'INSTALLED' ? 'dc-chip--accent' : ''"
                  >
                    {{ assistant.installState === 'UPDATABLE' ? '可更新' : assistant.installState === 'INSTALLED' ? '已安装' : '未安装' }}
                  </span>
                </span>
                <span class="dc-hint">{{ assistant.roleSummary }}</span>
                <span class="dc-hint">已安装 {{ assistant.installedSkillCount }} 个 Skill</span>
              </span>
            </label>
          </li>
        </ul>

        <p v-if="checking" class="dc-row dc-hint" role="status" aria-live="polite">
          <span class="dc-spinner" aria-hidden="true" />正在校验所选助手的依赖与冲突
        </p>

        <section v-else-if="check" class="dc-card dc-card--flat target__checks">
          <p class="dc-section-label">安装前校验</p>
          <div v-for="item in check.checks" :key="item.key" class="dc-row target__check">
            <span class="target__glyph" :class="item.passed ? 'target__glyph--ok' : 'target__glyph--bad'">
              <component :is="item.passed ? CircleCheck : CircleClose" aria-hidden="true" />
            </span>
            <span>
              <span>{{ item.label }}</span>
              <span v-if="item.reason" class="dc-hint">{{ item.reason }}</span>
              <span v-if="item.conflictingSkillName" class="dc-hint dc-hint--clay">
                与已安装的 {{ item.conflictingSkillName }} 冲突<template v-if="item.overlappingCapability">
                  ，重叠能力：{{ item.overlappingCapability }}</template>
              </span>
            </span>
          </div>
        </section>

        <p v-if="actionError" class="dc-hint dc-hint--danger" role="alert">{{ actionError }}</p>
      </template>
    </div>

    <footer class="target__foot">
      <button class="dc-button dc-button--text" type="button" @click="router.back()">取消</button>
      <button
        class="dc-button dc-button--primary"
        type="button"
        :disabled="!canInstall"
        :aria-busy="installing"
        @click="install"
      >
        <span v-if="installing" class="dc-spinner" aria-hidden="true" />
        {{ installing ? '正在提交' : '开始安装' }}
      </button>
    </footer>
  </div>
</template>

<style scoped src="./install-target.css"></style>
