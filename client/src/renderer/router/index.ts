/*
 * 客户端路由。
 *
 * 分组顺序对应 UI 清单：启动与授权、登录注册、工作台与会话、会话资料、
 * 助手创建、Skill 大厅、成果区、积分、手机渠道、设置、U 盘授权、关于与法务、错误页。
 *
 * 守卫只判断会话是否存在（真实登录或开发会话），不伪造用户身份。
 */

import { createRouter, createWebHashHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'
import AppShell from '../layouts/AppShell.vue'
import SettingsLayout from '../layouts/SettingsLayout.vue'
import { useSessionStore } from '../../stores/session-store'
import { uiSpecRedirects } from './spec-routes'

const routes: RouteRecordRaw[] = [
  // 1 启动与授权
  { path: '/', redirect: { name: 'boot-splash' } },
  { path: '/boot', name: 'boot-splash', component: () => import('../pages/boot/SplashPage.vue') },
  { path: '/boot/self-check', name: 'boot-self-check', component: () => import('../pages/boot/SelfCheckPage.vue') },
  { path: '/boot/diagnostics', name: 'diagnostics', component: () => import('../pages/boot/DiagnosticsPage.vue') },
  { path: '/boot/no-device', name: 'boot-no-device', component: () => import('../pages/boot/NoDevicePage.vue') },
  {
    path: '/boot/unauthorized-device',
    name: 'boot-unauthorized-device',
    component: () => import('../pages/boot/UnauthorizedDevicePage.vue'),
  },
  { path: '/boot/update', name: 'boot-update', component: () => import('../pages/boot/UpdatePage.vue') },

  // 2 登录与注册
  { path: '/login', name: 'login', component: () => import('../pages/auth/LoginPage.vue') },
  {
    path: '/login/wechat',
    name: 'login-wechat',
    component: () => import('../pages/auth/LoginPage.vue'),
    props: { initialMethod: 'wechat' },
  },
  {
    path: '/register/profile',
    name: 'register-profile',
    component: () => import('../pages/auth/RegisterProfilePage.vue'),
  },
  {
    path: '/register/agreements',
    name: 'register-agreements',
    component: () => import('../pages/auth/AgreementGatePage.vue'),
  },
  {
    path: '/legal/:documentKey',
    name: 'legal-document',
    component: () => import('../pages/about/LegalDocumentPage.vue'),
  },
  { path: '/bind-device', name: 'bind-device', redirect: { name: 'boot-unauthorized-device' } },
  {
    path: '/bind-device/conflict',
    name: 'bind-device-conflict',
    redirect: { name: 'boot-unauthorized-device' },
  },

  // 3 主界面及其下所有功能区
  {
    path: '/app',
    component: AppShell,
    meta: { requiresSession: true },
    children: [
      { path: '', redirect: { name: 'workspace' } },

      // 3.1 工作台与会话
      { path: 'workspace', name: 'workspace', component: () => import('../pages/workspace/WorkspaceHomePage.vue') },
      {
        path: 'workspace/sessions/:sessionId',
        name: 'workspace-session',
        component: () => import('../pages/workspace/SessionPage.vue'),
      },
      {
        path: 'workspace/sessions/:sessionId/rename',
        name: 'session-rename',
        component: () => import('../pages/workspace/SessionRenamePage.vue'),
      },
      {
        path: 'workspace/sessions/:sessionId/export',
        name: 'session-export',
        component: () => import('../pages/workspace/SessionExportPage.vue'),
      },
      {
        path: 'workspace/sessions/:sessionId/delete',
        name: 'session-delete',
        redirect: (to) => ({
          name: 'workspace-session',
          params: { sessionId: to.params.sessionId },
        }),
      },
      {
        path: 'workspace/tasks/:taskId',
        name: 'task-detail',
        component: () => import('../pages/workspace/TaskDetailPage.vue'),
      },
      {
        path: 'workspace/permission-prompts/:promptId',
        name: 'skill-permission',
        component: () => import('../pages/workspace/SkillPermissionPage.vue'),
      },

      // 3.2 会话资料
      {
        path: 'workspace/sessions/:sessionId/materials',
        name: 'material-list',
        component: () => import('../pages/material/MaterialListPage.vue'),
      },
      {
        path: 'workspace/sessions/:sessionId/materials/:materialId/delete',
        name: 'material-delete',
        component: () => import('../pages/material/MaterialDeletePage.vue'),
      },

      // 3.3 助手创建与管理
      {
        path: 'assistants/create',
        name: 'assistant-create',
        component: () => import('../pages/assistant/CreateWizardPage.vue'),
      },
      {
        path: 'assistants/create/name',
        name: 'assistant-create-name',
        component: () => import('../pages/assistant/NameStepPage.vue'),
      },
      {
        path: 'assistants/create/avatar',
        name: 'assistant-create-avatar',
        component: () => import('../pages/assistant/AvatarStepPage.vue'),
      },
      {
        path: 'assistants/create/summary',
        name: 'assistant-create-summary',
        component: () => import('../pages/assistant/SummaryStepPage.vue'),
      },
      {
        path: 'assistants/:assistantId/role-instruction',
        name: 'assistant-role-instruction',
        component: () => import('../pages/assistant/RoleInstructionPage.vue'),
      },
      {
        path: 'assistants/:assistantId/created',
        name: 'assistant-created',
        component: () => import('../pages/assistant/AssistantCreatedPage.vue'),
      },
      {
        path: 'assistants/:assistantId/delete',
        name: 'assistant-delete',
        component: () => import('../pages/assistant/DeleteAssistantPage.vue'),
      },

      // 3.4 Skill 大厅
      { path: 'skills', name: 'skill-market', component: () => import('../pages/skill/SkillMarketPage.vue') },
      {
        path: 'skills/installed',
        name: 'skill-installed',
        component: () => import('../pages/skill/InstalledSkillsPage.vue'),
      },
      {
        path: 'skills/:skillId',
        name: 'skill-detail',
        component: () => import('../pages/skill/SkillDetailPage.vue'),
      },
      {
        path: 'skills/:skillId/install',
        name: 'skill-install-target',
        component: () => import('../pages/skill/InstallTargetPage.vue'),
      },
      {
        path: 'skills/installations/:installationId',
        name: 'skill-install-progress',
        component: () => import('../pages/skill/InstallProgressPage.vue'),
      },
      {
        path: 'skills/installed/:installationId/uninstall',
        name: 'skill-uninstall',
        component: () => import('../pages/skill/UninstallSkillPage.vue'),
      },

      // 3.5 成果区
      { path: 'results', name: 'result-library', component: () => import('../pages/result/ResultLibraryPage.vue') },
      {
        path: 'results/:fileId',
        name: 'result-preview',
        component: () => import('../pages/result/ResultPreviewPage.vue'),
      },
      {
        path: 'results/:fileId/reference',
        name: 'result-reference',
        component: () => import('../pages/result/ReferenceResultPage.vue'),
      },
      {
        path: 'results/:fileId/delete',
        name: 'result-delete',
        component: () => import('../pages/result/DeleteResultPage.vue'),
      },

      // 3.6 积分
      { path: 'points', name: 'points-overview', component: () => import('../pages/points/PointsOverviewPage.vue') },
      { path: 'points/recharge', name: 'points-recharge', component: () => import('../pages/points/RechargePage.vue') },
      { path: 'points/flows', name: 'points-flows', component: () => import('../pages/points/PointsFlowPage.vue') },
      { path: 'points/orders', name: 'points-orders', component: () => import('../pages/points/OrderHistoryPage.vue') },
      {
        path: 'points/orders/:orderId/payment',
        name: 'points-payment',
        component: () => import('../pages/points/PaymentPage.vue'),
      },
      {
        path: 'points/orders/:orderId/invoice',
        name: 'points-invoice',
        component: () => import('../pages/points/InvoicePage.vue'),
      },

      // 3.7 手机聊天渠道
      { path: 'channels', name: 'channel-list', component: () => import('../pages/channel/ChannelListPage.vue') },
      {
        path: 'channels/:channelId/bind',
        name: 'channel-bind',
        component: () => import('../pages/channel/BindChannelPage.vue'),
      },
      {
        path: 'channels/:channelId/unbind',
        name: 'channel-unbind',
        component: () => import('../pages/channel/UnbindChannelPage.vue'),
      },

      // 3.8 设置
      {
        path: 'settings',
        component: SettingsLayout,
        children: [
          { path: '', name: 'settings', component: () => import('../pages/settings/PreferencesPage.vue') },
          {
            path: 'preferences',
            name: 'settings-preferences',
            component: () => import('../pages/settings/PreferencesPage.vue'),
          },
          {
            path: 'account-security',
            name: 'settings-account-security',
            component: () => import('../pages/settings/AccountSecurityPage.vue'),
          },
          {
            path: 'diagnostics',
            name: 'settings-diagnostics',
            component: () => import('../pages/settings/diagnostics/SettingsDiagnosticsPage.vue'),
          },
          { path: 'storage', name: 'settings-storage', component: () => import('../pages/settings/StoragePage.vue') },
          { path: 'privacy', name: 'settings-privacy', component: () => import('../pages/settings/PrivacyPage.vue') },
          {
            path: 'cancel-account',
            name: 'settings-cancel-account',
            component: () => import('../pages/settings/CancelAccountPage.vue'),
          },
          { path: 'about', name: 'about', component: () => import('../pages/about/AboutPage.vue') },
        ],
      },
      {
        path: 'notifications',
        name: 'notifications',
        component: () => import('../pages/settings/NotificationsPage.vue'),
      },
      { path: 'safe-exit', name: 'safe-exit', component: () => import('../pages/settings/SafeExitPage.vue') },

      // 3.9 U 盘授权
      {
        path: 'device',
        name: 'device-management',
        component: () => import('../pages/device/DeviceManagementPage.vue'),
      },
      {
        path: 'device/conflict',
        name: 'device-conflict',
        component: () => import('../pages/device/DeviceConflictPage.vue'),
      },
      {
        path: 'device/unbind',
        name: 'device-unbind',
        component: () => import('../pages/device/UnbindDevicePage.vue'),
      },

      // 3.10 关于与法务
      { path: 'about', redirect: { name: 'about' } },
    ],
  },

  ...uiSpecRedirects,

  // 4 错误
  { path: '/:pathMatch(.*)*', name: 'not-found', component: () => import('../pages/error/NotFoundPage.vue') },
]

export const router = createRouter({ history: createWebHashHistory(), routes })

router.beforeEach((to) => {
  if (to.meta.requiresSession !== true) return true
  const session = useSessionStore()
  if (session.hasSession) return true
  return { name: 'login', query: { redirect: to.fullPath } }
})
