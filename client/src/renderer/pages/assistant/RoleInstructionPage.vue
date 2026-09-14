<script setup lang="ts">
/**
 * 角色指令编辑（产品第 7 章第二层提示词）。
 *
 * 只编辑角色层。平台根规则不下发、不展示、不可编辑。
 * 保存携带乐观锁 version，版本冲突时提示重新加载，不静默覆盖用户改动。
 */
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { AssistantRoleInstruction } from '../../../api/contract/assistant'
import { ClientApiError, apiErrorMessage } from '../../../api/core/errors'
import { assistantEndpoints } from '../../../api/endpoints'
import { getRoleInstruction, updateRoleInstruction } from '../../../api/modules/assistant'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import { formatDateTime } from '../../utils/format'

const route = useRoute()
const router = useRouter()

const assistantId = computed(() => String(route.params.assistantId))
const instruction = ref<AssistantRoleInstruction | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)

const roleInstruction = ref('')
const deliveryFormat = ref('')
const examples = ref<{ userMessage: string; assistantReply: string }[]>([])

const saving = ref(false)
const saveError = ref<string | null>(null)
const saveHint = ref<string | null>(null)
const conflict = ref(false)

const canSave = computed(() => roleInstruction.value.trim().length > 0 && !saving.value && !conflict.value)

async function load(): Promise<void> {
  loading.value = true
  loadError.value = null
  conflict.value = false
  try {
    const result = await getRoleInstruction(assistantId.value)
    instruction.value = result
    roleInstruction.value = result.roleInstruction
    deliveryFormat.value = result.defaultDeliveryFormat
    examples.value = result.examples.map((example) => ({
      userMessage: example.userMessage,
      assistantReply: example.assistantReply,
    }))
  } catch (error) {
    instruction.value = null
    loadError.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

function addExample(): void {
  examples.value = [...examples.value, { userMessage: '', assistantReply: '' }]
}

function removeExample(index: number): void {
  examples.value = examples.value.filter((_, position) => position !== index)
}

async function save(): Promise<void> {
  const current = instruction.value
  if (!current) return
  saving.value = true
  saveError.value = null
  saveHint.value = null
  try {
    const updated = await updateRoleInstruction(assistantId.value, {
      roleInstruction: roleInstruction.value.trim(),
      defaultDeliveryFormat: deliveryFormat.value.trim(),
      examples: examples.value.filter((example) => example.userMessage.trim().length > 0),
      version: current.version,
    })
    instruction.value = updated
    saveHint.value = '已保存。'
  } catch (error) {
    /* 版本冲突说明别处已修改，必须让用户看到最新内容再决定，不能覆盖。 */
    if (error instanceof ClientApiError && error.status === 409) {
      conflict.value = true
      saveError.value = '这份角色指令已在别处被修改，请重新加载后再编辑。'
    } else {
      saveError.value = apiErrorMessage(error)
    }
  } finally {
    saving.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <div class="role">
    <PageHeader title="角色指令" description="调整这只 dong虾 的岗位定位与输出习惯">
      <template #actions>
        <button class="dc-button dc-button--text" type="button" @click="router.back()">返回</button>
      </template>
    </PageHeader>

    <div class="role__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="assistantEndpoints.roleInstruction(assistantId)" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!instruction" state="error" :message="loadError" @retry="load" />

      <template v-else>
        <p class="dc-hint">
          最近更新 {{ formatDateTime(instruction.updatedAt) }} ·
          {{ instruction.lastUpdatedBy === 'AI_WIZARD' ? '由创建向导生成' : '由你手工编辑' }}
        </p>

        <section v-if="instruction.capableTasks.length > 0 || instruction.excludedTasks.length > 0" class="dc-card dc-card--flat role__scope">
          <div v-if="instruction.capableTasks.length > 0">
            <p class="dc-section-label">能做</p>
            <p v-for="task in instruction.capableTasks" :key="task" class="dc-hint">· {{ task }}</p>
          </div>
          <div v-if="instruction.excludedTasks.length > 0">
            <p class="dc-section-label">不做</p>
            <p v-for="task in instruction.excludedTasks" :key="task" class="dc-hint">· {{ task }}</p>
          </div>
        </section>

        <label class="dc-field">
          <span class="dc-label">角色指令</span>
          <textarea v-model="roleInstruction" class="dc-input role__textarea" rows="10" />
        </label>

        <label class="dc-field">
          <span class="dc-label">默认交付格式</span>
          <input v-model="deliveryFormat" class="dc-input" type="text" />
        </label>

        <section class="dc-stack">
          <div class="dc-row">
            <h2 class="dc-section-label dc-grow">示例问答</h2>
            <button class="dc-button dc-button--text" type="button" @click="addExample">添加示例</button>
          </div>
          <div v-for="(example, index) in examples" :key="index" class="role__example">
            <input v-model="example.userMessage" class="dc-input" type="text" placeholder="用户会怎么问" />
            <textarea v-model="example.assistantReply" class="dc-input" rows="3" placeholder="希望它怎么回答" />
            <button class="dc-button dc-button--text" type="button" @click="removeExample(index)">移除</button>
          </div>
          <p v-if="examples.length === 0" class="dc-hint">还没有示例。</p>
        </section>

        <p v-if="saveError" class="dc-hint dc-hint--danger">{{ saveError }}</p>
        <p v-if="saveHint" class="dc-hint">{{ saveHint }}</p>
      </template>
    </div>

    <footer class="role__foot">
      <button v-if="conflict" class="dc-button dc-button--outlined" type="button" @click="load">重新加载</button>
      <button class="dc-button dc-button--primary" type="button" :disabled="!canSave" @click="save">
        <span v-if="saving" class="dc-spinner" aria-hidden="true" />
        保存
      </button>
    </footer>
  </div>
</template>

<style scoped>
.role {
  display: grid;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr) auto;
}

.role__body {
  display: grid;
  max-width: 760px;
  align-content: start;
  gap: var(--dc-space-4);
  padding: var(--dc-space-5) var(--dc-space-6);
}

.role__scope {
  display: grid;
  gap: var(--dc-space-3);
  grid-template-columns: 1fr 1fr;
}

.role__textarea {
  line-height: var(--dc-leading-relaxed);
  resize: vertical;
}

.role__example {
  display: grid;
  gap: var(--dc-space-2);
  padding: var(--dc-space-3);
  border: 1px solid var(--dc-border);
  border-radius: var(--dc-radius-sm);
}

.role__foot {
  display: flex;
  justify-content: flex-end;
  gap: var(--dc-space-2);
  padding: var(--dc-space-3) var(--dc-space-6);
  border-top: 1px solid var(--dc-border);
  background: var(--dc-surface);
}
</style>
