<script setup lang="ts">
/**
 * 消息气泡。用户消息右对齐，助手消息左对齐并带头像。
 * 手机渠道来源的消息在气泡上标明来源平台（产品 12.x）。
 */
import { computed } from 'vue'
import type { ChatMessage } from '../../../api/contract/session'
import type { ResultFile } from '../../../api/contract/file'
import AssistantAvatar from '../shared/AssistantAvatar.vue'
import FileTypeGlyph from '../shared/FileTypeGlyph.vue'
import { formatBytes, formatTime } from '../../utils/format'

const props = defineProps<{
  readonly message: ChatMessage
  readonly assistantName: string | null
  readonly assistantAvatarUrl: string | null
  readonly generatedResults: readonly ResultFile[]
}>()

const emit = defineEmits<{ openResult: [fileId: string] }>()

const localMedia = computed(() => props.message.role === 'ASSISTANT'
  ? props.generatedResults.flatMap((result) => {
    if (result.fileKind !== 'IMAGE' && result.fileKind !== 'VIDEO') return []
    const url = window.dongclawDesktop?.portableResultContentUrl(result.fileId)
    return url ? [{ result, url }] : []
  })
  : [])

const generatedMedia = computed(() => {
  if (props.message.role !== 'ASSISTANT') return null
  const match = props.message.content.match(/^(图片|视频)已生成：\s*\n(https:\/\/\S+|data:image\/\S+)$/)
  if (!match?.[1] || !match[2]) return null
  return { kind: match[1] === '图片' ? 'IMAGE' : 'VIDEO', url: match[2] } as const
})
</script>

<template>
  <article class="bubble" :class="message.role === 'USER' ? 'bubble--user' : 'bubble--assistant'">
    <AssistantAvatar
      v-if="message.role === 'ASSISTANT'"
      :url="assistantAvatarUrl"
      :name="assistantName"
      :size="36"
      class="bubble__avatar"
    />

    <div class="bubble__stack">
      <p v-if="message.role === 'ASSISTANT'" class="bubble__sender">{{ assistantName ?? 'dong虾助手' }}</p>
      <p v-if="message.originChannelLabel" class="bubble__origin">
        <span class="dc-chip">来自 {{ message.originChannelLabel }}</span>
      </p>

      <div class="bubble__body">
        <p v-if="localMedia.length === 0 && !generatedMedia" class="bubble__text">{{ message.content }}</p>
        <div v-if="localMedia.length > 0" class="bubble__media-list">
          <figure v-for="media in localMedia" :key="media.result.fileId" class="bubble__media bubble__media--local">
            <img v-if="media.result.fileKind === 'IMAGE'" :src="media.url" :alt="media.result.fileName" />
            <video v-else :src="media.url" controls preload="metadata">当前客户端无法播放这个视频格式。</video>
            <figcaption class="bubble__media-caption">
              <span class="dc-truncate">{{ media.result.fileName }}</span>
              <button class="dc-button dc-button--text" type="button" @click="emit('openResult', media.result.fileId)">
                查看成果
              </button>
            </figcaption>
          </figure>
        </div>
        <figure v-else-if="generatedMedia" class="bubble__media">
          <img v-if="generatedMedia.kind === 'IMAGE'" :src="generatedMedia.url" alt="AI 生成图片" />
          <video v-else :src="generatedMedia.url" controls preload="metadata">你的客户端无法播放该视频。</video>
          <a :href="generatedMedia.url" target="_blank" rel="noreferrer">在新窗口打开{{ generatedMedia.kind === 'IMAGE' ? '图片' : '视频' }}</a>
        </figure>

        <ul v-if="message.attachments.length > 0" class="bubble__attachments">
          <li v-for="attachment in message.attachments" :key="attachment.attachmentId" class="bubble__attachment">
            <img
              v-if="attachment.thumbnailUrl && attachment.fileType.startsWith('image/')"
              class="bubble__attachment-image"
              :src="attachment.thumbnailUrl"
              :alt="attachment.fileName"
            />
            <FileTypeGlyph v-else :kind="'OTHER'" :size="26" />
            <span class="bubble__attachment-body">
              <span class="dc-truncate">{{ attachment.fileName }}</span>
              <span class="dc-hint">{{ formatBytes(attachment.sizeBytes) }}</span>
            </span>
          </li>
        </ul>
      </div>

      <p class="bubble__time">{{ formatTime(message.createdAt) }}</p>
    </div>
  </article>
</template>

<style scoped>
.bubble {
  display: flex;
  max-width: 100%;
  align-items: flex-start;
  gap: var(--dc-space-2);
}

.bubble--user {
  flex-direction: row-reverse;
}

.bubble__avatar {
  margin-top: 2px;
}

.bubble__stack {
  display: grid;
  max-width: min(720px, 82%);
  gap: var(--dc-space-1);
}

.bubble--user .bubble__stack {
  justify-items: end;
}

.bubble__body {
  padding: var(--dc-space-1) 0;
  background: var(--dc-surface);
}

.bubble--user .bubble__body {
  padding: var(--dc-space-3) var(--dc-space-4);
  border-radius: var(--dc-radius);
  background: var(--dc-surface-strong);
}

.bubble__text {
  font-size: var(--dc-text-md);
  line-height: var(--dc-leading-relaxed);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.bubble__media {
  display: grid;
  max-width: 640px;
  gap: var(--dc-space-2);
}

.bubble__media img,
.bubble__media video {
  width: 100%;
  max-height: 520px;
  border-radius: var(--dc-radius);
  object-fit: contain;
  background: var(--dc-surface-sub);
}

.bubble__media a {
  color: var(--dc-accent-strong);
  font-size: var(--dc-text-sm);
}

.bubble__media--local {
  width: min(640px, 72vw);
  margin: 0;
}

.bubble__media-list { display: grid; gap: var(--dc-space-3); }

.bubble__media-caption {
  display: flex;
  min-width: 0;
  align-items: center;
  justify-content: space-between;
  gap: var(--dc-space-2);
  color: var(--dc-text-sub);
  font-size: var(--dc-text-sm);
}

.bubble__media-caption > span { min-width: 0; }

.bubble__attachments {
  display: grid;
  gap: var(--dc-space-2);
  margin-top: var(--dc-space-3);
}

.bubble__attachment {
  display: flex;
  align-items: center;
  gap: var(--dc-space-2);
}

.bubble__attachment-body {
  display: grid;
  min-width: 0;
  gap: 1px;
}

.bubble__attachment-image {
  width: min(360px, 56vw);
  max-height: 360px;
  border-radius: var(--dc-radius);
  object-fit: contain;
  background: var(--dc-surface-sub);
}

.bubble__attachment:has(.bubble__attachment-image) {
  display: grid;
}

.bubble__time,
.bubble__origin,
.bubble__sender {
  color: var(--dc-text-sub);
  font-size: var(--dc-text-xs);
}

.bubble__sender { color: var(--dc-text-sub); font-weight: 600; }
</style>
