/*
 * 客户端接口清单。每个页面按钮都必须能在这里找到唯一的目标接口路径，
 * 不允许存在没有接口归属的按钮。这里只是路径常量与文档，不含任何业务数据。
 *
 * 客户端业务接口统一前缀 /api/client/v1，与管理员端 /api/admin/v1 平行。
 * 健康检查沿用 /api/v1/health。
 */

export const CLIENT_API_PREFIX = '/api/client/v1'

const p = (path: string): string => `${CLIENT_API_PREFIX}${path}`

export const authEndpoints = {
  loginMethods: p('/auth/login-methods'),
  sendVerificationCode: p('/auth/verification-codes'),
  phoneLogin: p('/auth/login/phone'),
  developmentLogin: p('/auth/login/development'),
  wechatQrCode: p('/auth/login/wechat/qr-codes'),
  wechatQrStatus: (qrCodeId: string): string => p(`/auth/login/wechat/qr-codes/${qrCodeId}`),
  completeRegistration: p('/auth/registration/profile'),
  refresh: p('/auth/refresh'),
  logout: p('/auth/logout'),
  currentUser: p('/auth/me'),
} as const

export const agreementEndpoints = {
  requiredVersions: p('/agreements/required'),
  document: (documentKey: string): string => p(`/agreements/${documentKey}`),
  accept: p('/agreements/acceptances'),
} as const

export const deviceEndpoints = {
  currentBinding: p('/devices/binding'),
  bind: p('/devices/binding'),
  unbind: p('/devices/binding/unbind'),
  conflict: p('/devices/binding/conflict'),
  authorizationCheck: p('/devices/binding/authorization-check'),
  storage: p('/devices/storage'),
  loginDevices: p('/devices/login-records'),
} as const

export const bootEndpoints = {
  selfCheck: p('/boot/self-check'),
  versionCheck: p('/boot/version-check'),
  announcements: p('/boot/announcements'),
} as const

export const assistantEndpoints = {
  officialCatalog: p('/assistants/official'),
  customList: p('/assistants/custom'),
  createCustom: p('/assistants/custom'),
  customDetail: (assistantId: string): string => p(`/assistants/custom/${assistantId}`),
  deleteCustom: (assistantId: string): string => p(`/assistants/custom/${assistantId}`),
  roleInstruction: (assistantId: string): string => p(`/assistants/custom/${assistantId}/role-instruction`),
  updateRoleInstruction: (assistantId: string): string => p(`/assistants/custom/${assistantId}/role-instruction`),
  wizardSessions: p('/assistants/wizard/sessions'),
  wizardSession: (wizardSessionId: string): string => p(`/assistants/wizard/sessions/${wizardSessionId}`),
  wizardReply: (wizardSessionId: string): string => p(`/assistants/wizard/sessions/${wizardSessionId}/turns`),
  nameCheck: p('/assistants/name-check'),
} as const

export const avatarEndpoints = {
  library: p('/avatars/library'),
  candidates: p('/avatars/candidates'),
  regenerate: p('/avatars/candidates/regenerate'),
} as const

export const sessionEndpoints = {
  list: p('/sessions'),
  create: p('/sessions'),
  detail: (sessionId: string): string => p(`/sessions/${sessionId}`),
  rename: (sessionId: string): string => p(`/sessions/${sessionId}/title`),
  remove: (sessionId: string): string => p(`/sessions/${sessionId}`),
  pin: (sessionId: string): string => p(`/sessions/${sessionId}/pin`),
  export: (sessionId: string): string => p(`/sessions/${sessionId}/export`),
  opening: (sessionId: string): string => p(`/sessions/${sessionId}/opening`),
  messages: (sessionId: string): string => p(`/sessions/${sessionId}/messages`),
  sendMessage: (sessionId: string): string => p(`/sessions/${sessionId}/messages`),
  interrupt: (sessionId: string): string => p(`/sessions/${sessionId}/interrupt`),
  context: (sessionId: string): string => p(`/sessions/${sessionId}/context`),
  compactContext: (sessionId: string): string => p(`/sessions/${sessionId}/context/compact`),
  search: p('/sessions/search'),
} as const

export const taskEndpoints = {
  create: p('/tasks'),
  estimate: (taskId: string): string => p(`/tasks/${taskId}/points-estimate`),
  confirm: (taskId: string): string => p(`/tasks/${taskId}/confirm`),
  status: (taskId: string): string => p(`/tasks/${taskId}/status`),
  events: (taskId: string): string => p(`/tasks/${taskId}/events`),
  detail: (taskId: string): string => p(`/tasks/${taskId}`),
  cancel: (taskId: string): string => p(`/tasks/${taskId}/cancel`),
  retry: (taskId: string): string => p(`/tasks/${taskId}/retry`),
  running: p('/tasks/running'),
  localActions: (taskId: string): string => p(`/tasks/${taskId}/local-actions`),
  completeLocalActions: (taskId: string): string => p(`/tasks/${taskId}/local-actions/complete`),
  permissionPrompt: (promptId: string): string => p(`/tasks/permission-prompts/${promptId}`),
  resolvePermission: (promptId: string): string => p(`/tasks/permission-prompts/${promptId}/resolve`),
} as const

export const fileEndpoints = {
  materials: (sessionId: string): string => p(`/sessions/${sessionId}/materials`),
  uploadMaterial: (sessionId: string): string => p(`/sessions/${sessionId}/materials`),
  removeMaterial: (sessionId: string, materialId: string): string =>
    p(`/sessions/${sessionId}/materials/${materialId}`),
  results: p('/results'),
  resultDetail: (fileId: string): string => p(`/results/${fileId}`),
  resultPreview: (fileId: string): string => p(`/results/${fileId}/preview`),
  resultDownload: (fileId: string): string => p(`/results/${fileId}/download`),
  reference: p('/results/references'),
  removeResult: (fileId: string): string => p(`/results/${fileId}`),
} as const

export const skillEndpoints = {
  categories: p('/skills/categories'),
  list: p('/skills'),
  detail: (skillId: string): string => p(`/skills/${skillId}`),
  installTargets: p('/skills/install-targets'),
  installCheck: p('/skills/install-check'),
  install: p('/skills/installations'),
  installProgress: (installationId: string): string => p(`/skills/installations/${installationId}`),
  cancelInstall: (installationId: string): string => p(`/skills/installations/${installationId}/cancel`),
  installed: p('/skills/installed'),
  toggle: (installationId: string): string => p(`/skills/installed/${installationId}/enabled`),
  update: (installationId: string): string => p(`/skills/installed/${installationId}/update`),
  updateAll: p('/skills/installed/update-all'),
  uninstall: (installationId: string): string => p(`/skills/installed/${installationId}`),
  updateCheck: p('/skills/update-check'),
} as const

export const pointsEndpoints = {
  overview: p('/points/overview'),
  balance: p('/points/balance'),
  rechargeCatalog: p('/points/recharge-catalog'),
  createOrder: p('/points/orders'),
  orderPaymentIntent: (orderId: string): string => p(`/points/orders/${orderId}/payment-intent`),
  orderStatus: (orderId: string): string => p(`/points/orders/${orderId}/status`),
  closeOrder: (orderId: string): string => p(`/points/orders/${orderId}/close`),
  flows: p('/points/flows'),
  orders: p('/points/orders'),
  invoiceRequests: p('/points/invoice-requests'),
} as const

export const channelEndpoints = {
  overview: p('/chat-channels'),
  bindingQr: p('/chat-channels/binding-sessions'),
  bindingStatus: (bindingSessionId: string): string => p(`/chat-channels/binding-sessions/${bindingSessionId}`),
  confirmBinding: (bindingSessionId: string): string =>
    p(`/chat-channels/binding-sessions/${bindingSessionId}/confirm`),
  unbind: (channelId: string): string => p(`/chat-channels/${channelId}/unbind`),
} as const

export const settingsEndpoints = {
  preferences: p('/settings/preferences'),
  updatePreferences: p('/settings/preferences'),
  privacy: p('/settings/privacy'),
  accountSecurity: p('/settings/account-security'),
  profileAvatar: p('/settings/profile/avatar'),
  profilePhone: p('/settings/profile/phone'),
  temporaryStorage: p('/settings/temporary-storage'),
  clearTemporaryFiles: p('/settings/temporary-storage/clear'),
  safeExitPrecheck: p('/settings/safe-exit-precheck'),
  exportPersonalData: p('/settings/personal-data-exports'),
  requestCancellation: p('/settings/cancellation-requests'),
  notifications: p('/notifications'),
  markNotificationsRead: p('/notifications/read-all'),
} as const

export const healthEndpoint = '/api/v1/health'
