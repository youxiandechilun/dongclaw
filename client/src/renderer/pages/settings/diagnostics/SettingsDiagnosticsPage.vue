<script setup lang="ts">
/** 设置内详细诊断；与启动登录前的诊断共用检查流程和结果组件。 */
import DiagnosticsPanel from '../../../components/diagnostics/DiagnosticsPanel.vue'
import PageHeader from '../../../components/shared/PageHeader.vue'
</script>

<template>
  <div class="settings-diagnostics">
    <PageHeader title="详细诊断" description="与启动自检使用同一套检查项目和诊断结果" />
    <div class="settings-diagnostics__body dc-scroll">
      <DiagnosticsPanel />
    </div>
  </div>
</template>

<style scoped>
.settings-diagnostics {
  display: grid;
  min-height: 0;
  background: var(--dc-canvas);
  grid-template-rows: auto minmax(0, 1fr);
}

.settings-diagnostics__body {
  max-width: 760px;
  padding: var(--dc-space-6) var(--dc-space-8);
}
</style>
