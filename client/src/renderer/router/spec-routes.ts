import type { RouteRecordRaw } from 'vue-router'

/**
 * UI 任务书中的公开路由入口。
 *
 * 业务页面仍由主路由中的 AppShell 子路由承载；这里仅提供设计文档约定的稳定入口，
 * 不影响接口地址、请求参数或请求协议。
 */
export const uiSpecRedirects: readonly RouteRecordRaw[] = [
  { path: '/auth/login', redirect: { name: 'login' } },
  { path: '/auth/register', redirect: { name: 'register-profile' } },
  { path: '/auth/agreement', redirect: { name: 'register-agreements' } },
  { path: '/auth/bind-usb', redirect: { name: 'bind-device' } },
  { path: '/workspace', redirect: { name: 'workspace' } },
  { path: '/results', redirect: { name: 'result-library' } },
  { path: '/wizard', redirect: { name: 'assistant-create' } },
  {
    path: '/assistant/:assistantId/config',
    redirect: (to) => ({ name: 'assistant-role-instruction', params: { assistantId: to.params.assistantId } }),
  },
  { path: '/skills', redirect: { name: 'skill-market' } },
  { path: '/points', redirect: { name: 'points-overview' } },
  { path: '/channels', redirect: { name: 'channel-list' } },
  { path: '/settings', redirect: { name: 'settings' } },
]
