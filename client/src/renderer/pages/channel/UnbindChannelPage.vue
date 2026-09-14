<script setup lang="ts">
/**
 * 解绑聊天渠道。解绑后手机端不能再派活，需要用户确认。
 * 目标接口 POST /api/client/v1/chat-channels/{channelId}/unbind
 */
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiErrorMessage } from '../../../api/core/errors'
import { channelEndpoints } from '../../../api/endpoints'
import { unbindChannel } from '../../../api/modules/channel'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import ModalShell from '../../components/shared/ModalShell.vue'

const route = useRoute()
const router = useRouter()

const channelId = computed(() => String(route.params.channelId))
const submitting = ref(false)
const errorMessage = ref<string | null>(null)

async function submit(): Promise<void> {
  submitting.value = true
  errorMessage.value = null
  try {
    await unbindChannel({ channelId: channelId.value })
    void router.replace({ name: 'channel-list' })
  } catch (error) {
    errorMessage.value = apiErrorMessage(error)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <ModalShell title="解绑这个渠道" tone="warning" :width="440" @close="router.back()">
    <EndpointNotice method="POST" :endpoint="channelEndpoints.unbind(channelId)" />

    <p>解绑后就不能从这个平台给 dong虾 派活了。</p>
    <p class="dc-hint">已经完成的任务与成果不受影响，之后可以随时重新绑定。</p>

    <p v-if="errorMessage" class="dc-hint dc-hint--danger">{{ errorMessage }}</p>

    <template #footer>
      <button class="dc-button dc-button--text" type="button" @click="router.back()">取消</button>
      <button class="dc-button dc-button--danger" type="button" :disabled="submitting" @click="submit">
        <span v-if="submitting" class="dc-spinner" aria-hidden="true" />
        解绑
      </button>
    </template>
  </ModalShell>
</template>
