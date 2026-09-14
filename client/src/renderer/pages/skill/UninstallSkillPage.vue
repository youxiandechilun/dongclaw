<script setup lang="ts">
/**
 * 卸载 Skill。不可逆，需要用户确认。
 * 目标接口 DELETE /api/client/v1/skills/installed/{installationId}
 */
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiErrorMessage } from '../../../api/core/errors'
import { skillEndpoints } from '../../../api/endpoints'
import { uninstallSkill } from '../../../api/modules/skill'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import ModalShell from '../../components/shared/ModalShell.vue'

const route = useRoute()
const router = useRouter()

const installationId = computed(() => String(route.params.installationId))
const submitting = ref(false)
const errorMessage = ref<string | null>(null)

async function submit(): Promise<void> {
  submitting.value = true
  errorMessage.value = null
  try {
    await uninstallSkill({ installationId: installationId.value })
    void router.replace({ name: 'skill-installed' })
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <ModalShell title="卸载这个 Skill" tone="danger" :width="440" @close="router.back()">
    <EndpointNotice method="DELETE" :endpoint="skillEndpoints.uninstall(installationId)" />

    <p class="dc-hint dc-hint--danger">
      卸载后这只 dong虾 会失去对应能力，安装包会从 U 盘移除。已产出的成果文件保留。
    </p>

    <p v-if="errorMessage" class="dc-hint dc-hint--danger">{{ errorMessage }}</p>

    <template #footer>
      <button class="dc-button dc-button--text" type="button" @click="router.back()">取消</button>
      <button class="dc-button dc-button--danger" type="button" :disabled="submitting" @click="submit">
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        卸载
      </button>
    </template>
  </ModalShell>
</template>
