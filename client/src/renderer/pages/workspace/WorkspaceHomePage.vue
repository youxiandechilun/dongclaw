<script setup lang="ts">
import { ChatDotRound, Plus } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import PageHeader from '../../components/shared/PageHeader.vue'

const router = useRouter()
</script>

<template>
  <div class="home">
    <PageHeader title="工作台" description="对话、任务和成果都从这里展开">
      <template #actions>
        <button class="dc-button dc-button--outlined" type="button" @click="router.push({ name: 'assistant-create' })">
          创建我的 dong虾
        </button>
      </template>
    </PageHeader>

    <main class="home__body">
      <section class="home__welcome" aria-labelledby="workspace-welcome-title">
        <span class="home__icon" aria-hidden="true"><ChatDotRound /></span>
        <div class="home__copy">
          <h2 id="workspace-welcome-title">选择一只 dong虾 开始对话</h2>
          <p>点击左侧 dong虾 右边的加号，会立即创建一个独立对话。</p>
        </div>
        <span class="home__example"><Plus aria-hidden="true" /> 新建对话</span>
      </section>
    </main>
  </div>
</template>

<style scoped src="./workspace-home.css"></style>
