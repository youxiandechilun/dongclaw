<script setup lang="ts">
/**
 * Skill 市场（产品第 8 章）。分类、列表、分页全部来自服务端。
 *
 * 客户端不写死分类，也不本地过滤搜索结果；筛选条件作为查询参数发给后端。
 * 目标接口 GET /api/client/v1/skills、GET /skills/categories
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import type { PageResult } from '../../../api/contract/common'
import type { SkillCategoryCatalog, SkillSummary } from '../../../api/contract/skill'
import { apiErrorMessage } from '../../../api/core/errors'
import { skillEndpoints } from '../../../api/endpoints'
import { getSkillCategories, getSkills } from '../../../api/modules/skill'
import EndpointNotice from '../../components/shared/EndpointNotice.vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import RequestState from '../../components/shared/RequestState.vue'
import SkillIcon from '../../components/skill/SkillIcon.vue'

const router = useRouter()

const PAGE_SIZE = 20

const catalog = ref<SkillCategoryCatalog | null>(null)
const page = ref<PageResult<SkillSummary> | null>(null)
const loading = ref(true)
const errorMessage = ref<string | null>(null)

const keyword = ref('')
const categoryId = ref<string | null>(null)
const pricing = ref<'ALL' | 'FREE' | 'REQUIRES_POINTS'>('ALL')
const compatibleOnly = ref(false)
const pageNo = ref(1)

/** 总页数由后端给出，客户端不按 total 自行推算。 */
const totalPages = computed(() => page.value?.totalPages ?? 1)

async function loadCatalog(): Promise<void> {
  try {
    catalog.value = await getSkillCategories()
  } catch {
    /* 分类失败不阻塞列表；列表区会显示自己的错误态。 */
    catalog.value = null
  }
}

async function loadSkills(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  try {
    page.value = await getSkills({
      pageNo: pageNo.value,
      pageSize: PAGE_SIZE,
      keyword: keyword.value.trim() === '' ? undefined : keyword.value.trim(),
      categoryId: categoryId.value ?? undefined,
      pricing: pricing.value,
      compatibleOnly: compatibleOnly.value,
    })
  } catch (error) {
    page.value = null
    errorMessage.value = apiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

let debounce: ReturnType<typeof setTimeout> | null = null
watch([keyword], () => {
  if (debounce !== null) clearTimeout(debounce)
  debounce = setTimeout(() => {
    pageNo.value = 1
    void loadSkills()
  }, 300)
})

watch([categoryId, pricing, compatibleOnly], () => {
  pageNo.value = 1
  void loadSkills()
})

watch(pageNo, () => void loadSkills())

onMounted(() => {
  void loadCatalog()
  void loadSkills()
})
</script>

<template>
  <div class="market">
    <PageHeader title="Skill大厅" description="为你创建的自定义 dong虾扩展专业能力">
      <template #actions>
        <button class="dc-button dc-button--outlined" type="button" @click="router.push({ name: 'skill-installed' })">
          已安装
          <span v-if="catalog && catalog.updatableCount > 0" class="dc-chip dc-chip--clay">
            {{ catalog.updatableCount }} 可更新
          </span>
        </button>
      </template>
    </PageHeader>

    <div class="market__filters">
      <input v-model="keyword" class="dc-input market__search" type="search" placeholder="搜索 Skill" />
      <select v-model="pricing" class="dc-input market__select">
        <option value="ALL">全部计费</option>
        <option value="FREE">免费</option>
        <option value="REQUIRES_POINTS">消耗积分</option>
      </select>
      <label class="dc-check">
        <input v-model="compatibleOnly" type="checkbox" />
        <span class="dc-hint">只看兼容我的 dong虾</span>
      </label>
    </div>

    <div v-if="catalog && catalog.categories.length > 0" class="dc-row market__categories">
      <button
        class="dc-chip dc-chip--button"
        :class="{ 'dc-chip--accent': categoryId === null }"
        type="button"
        @click="categoryId = null"
      >
        全部
      </button>
      <button
        v-for="category in catalog.categories"
        :key="category.categoryId"
        class="dc-chip dc-chip--button"
        :class="{ 'dc-chip--accent': categoryId === category.categoryId }"
        type="button"
        @click="categoryId = category.categoryId"
      >
        {{ category.label }} {{ category.count }}
      </button>
    </div>

    <div class="market__body dc-scroll">
      <EndpointNotice method="GET" :endpoint="skillEndpoints.list" />

      <RequestState v-if="loading" state="loading" />
      <RequestState v-else-if="!page" state="error" :message="errorMessage" @retry="loadSkills" />
      <RequestState
        v-else-if="page.items.length === 0"
        state="empty"
        empty-title="没有匹配的 Skill"
        empty-description="换个关键词或清掉筛选条件再试。"
      />

      <template v-else>
        <ul class="market__grid">
          <li v-for="skill in page.items" :key="skill.skillId">
            <button
              class="market__card"
              type="button"
              @click="router.push({ name: 'skill-detail', params: { skillId: skill.skillId } })"
            >
              <SkillIcon :icon-url="skill.iconUrl" :name="skill.name" />
              <span class="market__card-body">
                <span class="market__card-head">
                  <span class="market__name">{{ skill.name }}</span>
                  <span class="dc-chip">Skill</span>
                </span>
                <span class="dc-hint market__summary">{{ skill.summary }}</span>
                <span class="dc-hint">
                  {{ skill.publisher }}<template v-if="skill.publisherVerified"> · 已认证</template> · v{{ skill.version }}
                </span>
                <span class="market__tags">
                  <span class="dc-chip dc-chip--accent">仅用于自定义 dong虾</span>
                  <span v-if="skill.requiresPoints" class="dc-chip">消耗积分</span>
                  <span v-if="!skill.compatibleWithMyAssistants" class="dc-chip dc-chip--clay">不兼容</span>
                  <span v-for="tag in skill.tags" :key="tag" class="dc-chip">{{ tag }}</span>
                </span>
              </span>
            </button>
          </li>
        </ul>

        <div v-if="totalPages > 1" class="dc-row market__pager">
          <button class="dc-button dc-button--text" type="button" :disabled="pageNo <= 1" @click="pageNo -= 1">
            上一页
          </button>
          <span class="dc-hint">第 {{ pageNo }} / {{ totalPages }} 页</span>
          <button
            class="dc-button dc-button--text"
            type="button"
            :disabled="pageNo >= totalPages"
            @click="pageNo += 1"
          >
            下一页
          </button>
        </div>
      </template>
    </div>
  </div>
</template>

<style scoped src="./skill-market.css"></style>
