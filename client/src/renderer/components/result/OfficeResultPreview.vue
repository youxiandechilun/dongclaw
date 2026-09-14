<script setup lang="ts">
import { computed, ref } from 'vue'
import type { OfficePreview } from '../../../api/contract/file'

const props = defineProps<{ readonly preview: OfficePreview }>()

const selectedSheet = ref(0)
const selectedSlide = ref(0)
const workbook = computed(() => props.preview.kind === 'EXCEL' ? props.preview : null)
const presentation = computed(() => props.preview.kind === 'PPT' ? props.preview : null)
const activeSheet = computed(() => workbook.value?.sheets[selectedSheet.value] ?? null)
const activeSlide = computed(() => presentation.value?.slides[selectedSlide.value] ?? null)

function headingLevel(style: string): number {
  const match = /(?:Heading|标题)\s*([1-6])?/i.exec(style)
  return match ? Number(match[1] ?? 1) : 0
}
</script>

<template>
  <section v-if="preview.kind === 'WORD'" class="office-preview office-preview--word" aria-label="Word 文档预览">
    <article class="office-preview__paper">
      <template v-for="(block, index) in preview.blocks" :key="index">
        <component
          :is="`h${headingLevel(block.style)}`"
          v-if="block.type === 'PARAGRAPH' && headingLevel(block.style) > 0"
          class="office-preview__heading"
        >
          {{ block.text || ' ' }}
        </component>
        <p v-else-if="block.type === 'PARAGRAPH'" class="office-preview__paragraph">{{ block.text || ' ' }}</p>
        <div v-else class="office-preview__table-scroll dc-scroll">
          <table class="office-preview__table">
            <tbody>
              <tr v-for="(row, rowIndex) in block.rows" :key="rowIndex">
                <td v-for="(cell, cellIndex) in row" :key="cellIndex">{{ cell }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </template>
      <p v-if="preview.blocks.length === 0" class="office-preview__empty">文档中没有可显示的文字或表格。</p>
    </article>
    <p v-if="preview.truncated" class="office-preview__notice">文档较长，客户端显示前 400 个内容块；原文件内容保持完整。</p>
  </section>

  <section v-else-if="preview.kind === 'EXCEL'" class="office-preview office-preview--excel" aria-label="Excel 表格预览">
    <nav class="office-preview__tabs dc-scroll" aria-label="工作表">
      <button
        v-for="(sheet, index) in preview.sheets"
        :key="`${sheet.name}-${index}`"
        type="button"
        :class="{ 'office-preview__tab--active': selectedSheet === index }"
        @click="selectedSheet = index"
      >
        {{ sheet.name }}
      </button>
    </nav>
    <div v-if="activeSheet" class="office-preview__sheet dc-scroll">
      <table class="office-preview__table office-preview__table--sheet">
        <tbody>
          <tr v-for="(row, rowIndex) in activeSheet.rows" :key="rowIndex">
            <th scope="row">{{ rowIndex + 1 }}</th>
            <td v-for="(cell, cellIndex) in row" :key="cellIndex">{{ cell }}</td>
          </tr>
        </tbody>
      </table>
    </div>
    <p v-else class="office-preview__empty">工作簿中没有可显示的数据。</p>
    <p v-if="preview.truncated || activeSheet?.truncated" class="office-preview__notice">
      表格较大，客户端显示前 200 行、30 列和 12 个工作表；原文件内容保持完整。
    </p>
  </section>

  <section v-else class="office-preview office-preview--ppt" aria-label="PowerPoint 预览">
    <div v-if="activeSlide" class="office-preview__slide">
      <h2>{{ activeSlide.title }}</h2>
      <ul>
        <li v-for="(line, index) in activeSlide.lines" :key="index">{{ line }}</li>
      </ul>
    </div>
    <p v-else class="office-preview__empty">演示文稿中没有可显示的页面。</p>
    <nav v-if="presentation && presentation.slides.length > 1" class="office-preview__slide-nav dc-scroll" aria-label="幻灯片页面">
      <button
        v-for="(slide, index) in presentation.slides"
        :key="`${slide.title}-${index}`"
        type="button"
        :aria-current="selectedSlide === index ? 'page' : undefined"
        :class="{ 'office-preview__slide-button--active': selectedSlide === index }"
        @click="selectedSlide = index"
      >
        <span>{{ index + 1 }}</span>
        <strong>{{ slide.title }}</strong>
      </button>
    </nav>
    <p class="office-preview__counter">第 {{ selectedSlide + 1 }} 页，共 {{ presentation?.slides.length ?? 0 }} 页</p>
    <p v-if="preview.truncated" class="office-preview__notice">演示文稿较长，客户端显示前 100 页；原文件内容保持完整。</p>
  </section>
</template>

<style scoped>
.office-preview { display: grid; min-width: 0; gap: var(--dc-space-3); }
.office-preview__paper { width: min(794px, 100%); min-height: 960px; margin-inline: auto; padding: clamp(32px, 7vw, 72px); background: var(--dc-surface); box-shadow: 0 8px 28px rgb(31 41 55 / 10%); }
.office-preview__heading { margin-block: 1.5em .65em; color: var(--dc-text); line-height: 1.35; }
.office-preview__paper > :first-child { margin-block-start: 0; }
.office-preview__paragraph { min-height: 1.7em; line-height: 1.8; white-space: pre-wrap; overflow-wrap: anywhere; }
.office-preview__table-scroll { max-width: 100%; margin-block: var(--dc-space-4); overflow: auto; }
.office-preview__table { border-collapse: collapse; background: var(--dc-surface); }
.office-preview__table td,
.office-preview__table th { min-width: 96px; padding: 9px 12px; border: 1px solid var(--dc-border-strong); text-align: start; white-space: pre-wrap; }
.office-preview__table th { min-width: 44px; background: var(--dc-surface-sub); color: var(--dc-text-sub); text-align: center; }
.office-preview__tabs { display: flex; max-width: 100%; overflow-x: auto; border-bottom: 1px solid var(--dc-border); }
.office-preview__tabs button { flex: none; padding: 10px 16px; border: 0; background: transparent; color: var(--dc-text-sub); cursor: pointer; }
.office-preview__tabs button:focus-visible { outline: 2px solid var(--dc-accent); outline-offset: -2px; }
.office-preview__tabs .office-preview__tab--active { background: var(--dc-accent-weak); color: var(--dc-accent-strong); font-weight: 700; }
.office-preview__sheet { max-width: 100%; max-height: 64vh; overflow: auto; border: 1px solid var(--dc-border); }
.office-preview__table--sheet { min-width: 100%; }
.office-preview__table--sheet tr:first-child td { position: sticky; top: 0; background: var(--dc-accent-weak); font-weight: 700; }
.office-preview__slide { display: grid; width: min(960px, 100%); aspect-ratio: 16 / 9; margin-inline: auto; align-content: center; gap: var(--dc-space-6); padding: clamp(32px, 7vw, 80px); background: var(--dc-surface); box-shadow: 0 8px 28px rgb(31 41 55 / 10%); }
.office-preview__slide h2 { font-size: clamp(24px, 4vw, 44px); line-height: 1.25; overflow-wrap: anywhere; }
.office-preview__slide ul { display: grid; gap: var(--dc-space-3); padding-inline-start: 1.35em; font-size: clamp(15px, 2vw, 22px); line-height: 1.6; }
.office-preview__slide-nav { display: flex; max-width: 960px; margin-inline: auto; gap: var(--dc-space-2); overflow-x: auto; }
.office-preview__slide-nav button { display: grid; width: 150px; flex: none; gap: 3px; padding: 10px; border: 1px solid var(--dc-border); border-radius: var(--dc-radius-sm); background: var(--dc-surface); color: var(--dc-text); text-align: start; cursor: pointer; }
.office-preview__slide-nav span { color: var(--dc-text-sub); font-size: var(--dc-text-xs); }
.office-preview__slide-nav strong { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.office-preview__slide-nav .office-preview__slide-button--active { border-color: var(--dc-accent); background: var(--dc-accent-weak); }
.office-preview__counter,
.office-preview__notice,
.office-preview__empty { color: var(--dc-text-sub); text-align: center; }
.office-preview__notice { padding: var(--dc-space-2); background: var(--dc-surface-sub); }
</style>
