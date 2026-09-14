<script setup lang="ts">
/**
 * Skill 详情。权限、依赖、冲突、签名校验结果全部来自服务端。
 *
 * 签名未通过时突出提示并不引导安装；积分区间按能力口径展示，不出现模型名称。
 * 目标接口 GET /api/client/v1/skills/{skillId}
 */
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { SkillDetail } from '../../../api/contract/skill'
import { apiErrorMessage } from '../../../api/core/errors'
import { skillEndpoints } from '../../../api/endpoints'
import { getSkillDetail } from '../../../api/modules/skill'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatBytes, formatDateTime } from '../../utils/format'

const route = useRoute()
const router = useRouter()

const skillId = computed(() => String(route.params.skillId))
const skill = ref<SkillDetail | null>(null)
const loading = ref(true)
const errorMessage = ref<string | null>(null)

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  try {
    skill.value = await getSkillDetail(skillId.value)
  } catch (error) {
    skill.value = null
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <div class="skill">
    <PageHeader :title="skill?.name ?? 'Skill 详情'" :description="skill?.summary ?? null">
      <template #actions>
        <button class="dc-button dc-button--text" type="button" @click="router.push({ name: 'skill-market' })">
          返回市场
        </button>
        <button
          v-if="skill"
          class="dc-button dc-button--primary"
          type="button"
          :disabled="!skill.signatureVerified"
          @click="router.push({ name: 'skill-install-target', params: { skillId } })"
        >
          选择自定义 dong虾
        </button>
      </template>
    </PageHeader>

    <div class="skill__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="skillEndpoints.detail(skillId)" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!skill" state="error" :message="errorMessage" @retry="load" />

      <template v-else>
        <p v-if="!skill.signatureVerified" class="dc-hint dc-hint--danger">
          这个 Skill 的签名未通过校验，不建议安装。
        </p>
        <p v-if="skill.securityNote" class="dc-hint dc-hint--clay">{{ skill.securityNote }}</p>

        <section class="dc-card skill__card">
          <p class="dc-section-label">发布者</p>
          <p>
            {{ skill.publisher }}<template v-if="skill.publisherVerified"> · 已认证</template>
          </p>
          <p class="dc-hint">
            版本 v{{ skill.version }} · 安装包 {{ formatBytes(skill.packageSizeBytes) }}
          </p>
        </section>

        <section class="dc-card skill__card">
          <p class="dc-section-label">介绍</p>
          <p class="skill__prose">{{ skill.description }}</p>
        </section>

        <section v-if="skill.scenarios.length > 0" class="dc-card skill__card">
          <p class="dc-section-label">适用场景</p>
          <p v-for="scenario in skill.scenarios" :key="scenario" class="dc-hint">· {{ scenario }}</p>
        </section>

        <section v-if="skill.permissions.length > 0" class="dc-card skill__card">
          <p class="dc-section-label">需要的权限</p>
          <div v-for="permission in skill.permissions" :key="permission.key" class="skill__permission">
            <p>{{ permission.label }}</p>
            <p class="dc-hint">{{ permission.explanation }}</p>
          </div>
          <p v-if="skill.accessesNetwork" class="dc-hint dc-hint--clay">运行时会访问网络。</p>
        </section>

        <section v-if="skill.requiredLocalTools.length > 0" class="dc-card skill__card">
          <p class="dc-section-label">需要本机工具</p>
          <p v-for="tool in skill.requiredLocalTools" :key="tool" class="dc-hint">· {{ tool }}</p>
        </section>

        <section v-if="skill.supportedInputs.length > 0 || skill.supportedOutputs.length > 0" class="dc-card skill__card">
          <p class="dc-section-label">输入与输出</p>
          <p v-if="skill.supportedInputs.length > 0" class="dc-hint">支持输入 {{ skill.supportedInputs.join('、') }}</p>
          <p v-if="skill.supportedOutputs.length > 0" class="dc-hint">产出 {{ skill.supportedOutputs.join('、') }}</p>
        </section>

        <section v-if="skill.dependencies.length > 0 || skill.conflicts.length > 0" class="dc-card skill__card">
          <p class="dc-section-label">依赖与冲突</p>
          <p v-for="dependency in skill.dependencies" :key="dependency" class="dc-hint">依赖 {{ dependency }}</p>
          <p v-for="conflict in skill.conflicts" :key="conflict" class="dc-hint dc-hint--clay">
            与 {{ conflict }} 冲突
          </p>
        </section>

        <section v-if="skill.examples.length > 0" class="dc-card skill__card">
          <p class="dc-section-label">使用示例</p>
          <div v-for="example in skill.examples" :key="example.title" class="skill__example">
            <p>{{ example.title }}</p>
            <p class="dc-hint skill__prose">{{ example.body }}</p>
          </div>
        </section>

        <section v-if="skill.changelog.length > 0" class="dc-card skill__card">
          <p class="dc-section-label">更新记录</p>
          <div v-for="entry in skill.changelog" :key="entry.version" class="skill__changelog">
            <p class="dc-hint">v{{ entry.version }} · {{ formatDateTime(entry.releasedAt) }}</p>
            <p>{{ entry.note }}</p>
          </div>
        </section>
      </template>
    </div>
  </div>
</template>

<style scoped>
.skill {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr);
}

.skill__body {
  display: grid;
  max-width: 800px;
  align-content: start;
  gap: var(--dc-space-4);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.skill__card {
  display: grid;
  gap: var(--dc-space-2);
}

.skill__prose {
  line-height: var(--dc-leading-relaxed);
  white-space: pre-wrap;
}

.skill__permission,
.skill__example,
.skill__changelog {
  display: grid;
  gap: 2px;
}
</style>
