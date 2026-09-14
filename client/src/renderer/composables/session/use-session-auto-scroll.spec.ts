import { computed, effectScope, nextTick, ref } from 'vue'
import { describe, expect, it } from 'vitest'
import { useSessionAutoScroll } from './use-session-auto-scroll'

function scrollContainer(height: number): HTMLElement {
  return { scrollTop: 0, scrollHeight: height } as unknown as HTMLElement
}

function setScrollHeight(container: HTMLElement, height: number): void {
  Object.defineProperty(container, 'scrollHeight', { value: height, configurable: true })
}

async function settle(): Promise<void> {
  await nextTick()
  await nextTick()
}

describe('会话自动滚动', () => {
  it('消息已经缓存时，在滚动容器挂载后仍定位到最底部', async () => {
    const element = ref<HTMLElement | null>(null)
    const sessionId = ref('session-a')
    const messageCount = ref(20)
    const streamRevision = ref(0)
    const scope = effectScope()
    scope.run(() => useSessionAutoScroll(
      element, computed(() => sessionId.value),
      computed(() => streamRevision.value), computed(() => messageCount.value),
    ))

    const container = scrollContainer(2_400)
    element.value = container
    await settle()

    expect(container.scrollTop).toBe(2_400)
    scope.stop()
  })

  it('切换会话和收到新消息时重新定位到最底部', async () => {
    const container = scrollContainer(800)
    const element = ref<HTMLElement | null>(container)
    const sessionId = ref('session-a')
    const messageCount = ref(3)
    const streamRevision = ref(0)
    const scope = effectScope()
    scope.run(() => useSessionAutoScroll(
      element, computed(() => sessionId.value),
      computed(() => streamRevision.value), computed(() => messageCount.value),
    ))
    await settle()
    container.scrollTop = 100
    setScrollHeight(container, 1_600)

    sessionId.value = 'session-b'
    await settle()
    expect(container.scrollTop).toBe(1_600)

    container.scrollTop = 300
    setScrollHeight(container, 2_000)
    messageCount.value += 1
    await settle()
    expect(container.scrollTop).toBe(2_000)
    scope.stop()
  })
})
