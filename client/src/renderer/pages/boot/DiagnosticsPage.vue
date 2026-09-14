<script setup lang="ts">
/** 启动流程详细诊断；检查实现与设置页共用 DiagnosticsPanel。 */
import DiagnosticsPanel from '../../components/diagnostics/DiagnosticsPanel.vue'
import GateLayout from '../../layouts/GateLayout.vue'
</script>

<template>
  <GateLayout
    title="详细诊断"
    subtitle="供技术支持排查的完整信息"
    :width="640"
    body-height="clamp(420px, calc(100vh - 280px), 486px)"
    :show-compact-logo="false"
    reserve-footer-space
  >
    <DiagnosticsPanel contained show-back />
  </GateLayout>
</template>
