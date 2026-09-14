import { nextTick, watch, type ComputedRef, type Ref } from 'vue'

export function useSessionAutoScroll(
  element: Ref<HTMLElement | null>,
  sessionId: ComputedRef<string>,
  streamRevision: ComputedRef<number>,
  messageCount: ComputedRef<number>,
): void {
  watch([element, sessionId, streamRevision, messageCount], async () => {
    await nextTick()
    const container = element.value
    if (container) container.scrollTop = container.scrollHeight
  }, { immediate: true, flush: 'post' })
}
