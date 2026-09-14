<script setup lang="ts">
/** 启动闪屏。仅展示版本与加载状态，随后进入自检。 */
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import GateLayout from '../../layouts/GateLayout.vue'

const router = useRouter()
const clientVersion = ref(import.meta.env.VITE_DC_CLIENT_VERSION ?? '')

onMounted(() => {
  void router.replace({ name: 'boot-self-check' })
})
</script>

<template>
  <GateLayout title="dongclaw" subtitle="正在启动客户端">
    <div class="splash">
      <span class="dc-spinner" aria-hidden="true" />
      <p class="dc-hint">准备执行启动自检</p>
      <p v-if="clientVersion" class="dc-hint">客户端版本 {{ clientVersion }}</p>
    </div>
  </GateLayout>
</template>

<style scoped>
.splash {
  display: grid;
  justify-items: center;
  gap: var(--dc-space-2);
  padding: var(--dc-space-6) 0;
}
</style>
