import { createRouter, createWebHistory, type RouteRecordRaw } from "vue-router";
import { navigation, type PageKey } from "@/config/navigation";
import { useAuthStore } from "@/stores/auth";

const AdminShell = () => import("@/layouts/AdminShell.vue");
const LoginPage = () => import("@/pages/auth/LoginPage.vue");
const DashboardPage = () => import("@/pages/dashboard/DashboardPage.vue");
const ResourcePage = () => import("@/pages/resources/ResourcePage.vue");
const PointCostAuditPage = () => import("@/pages/audit/PointCostAuditPage.vue");
const PointCostAuditDetailPage = () => import("@/pages/audit/PointCostAuditDetailPage.vue");
const EntityDetailPage = () => import("@/pages/details/EntityDetailPage.vue");
const AiIntegrationPage = () => import("@/pages/ai-services/AiIntegrationPage.vue");

const resourceRoutes: RouteRecordRaw[] = navigation
  .flatMap((group) => group.items)
  .filter((item) => !["dashboard", "point-audit", "ai-services"].includes(item.key))
  .map((item) => ({
    path: item.path,
    name: item.key,
    component: ResourcePage,
    props: { pageKey: item.key },
    meta: { pageKey: item.key satisfies PageKey },
  }));

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: "/login",
      name: "login",
      component: LoginPage,
      meta: { public: true },
    },
    {
      path: "/",
      component: AdminShell,
      redirect: "/dashboard",
      children: [
        {
          path: "dashboard",
          name: "dashboard",
          component: DashboardPage,
          meta: { pageKey: "dashboard" },
        },
        {
          path: "ai/point-audit",
          name: "point-audit",
          component: PointCostAuditPage,
          meta: { pageKey: "point-audit" },
        },
        {
          path: "ai/point-audit/:id",
          name: "point-audit-detail",
          component: PointCostAuditDetailPage,
          meta: { pageKey: "point-audit" },
        },
        {
          path: "product/ai-services",
          name: "ai-services",
          component: AiIntegrationPage,
          meta: { pageKey: "ai-services" },
        },
        {
          path: "product/ai-services/advanced",
          name: "ai-services-advanced",
          component: ResourcePage,
          props: { pageKey: "ai-services" },
          meta: { pageKey: "ai-services" },
        },
        {
          path: "exceptions/:id",
          name: "exception-detail",
          component: EntityDetailPage,
          props: { detailKey: "exception" },
          meta: { pageKey: "exceptions" },
        },
        {
          path: "users/:id",
          name: "user-detail",
          component: EntityDetailPage,
          props: { detailKey: "user" },
          meta: { pageKey: "users" },
        },
        {
          path: "billing/orders/:id",
          name: "order-detail",
          component: EntityDetailPage,
          props: { detailKey: "order" },
          meta: { pageKey: "orders" },
        },
        {
          path: "billing/payments/channel/:id",
          name: "payment-channel-detail",
          component: EntityDetailPage,
          props: { detailKey: "payment-channel" },
          meta: { pageKey: "payments" },
        },
        {
          path: "billing/payments/callback/:id",
          name: "payment-callback-detail",
          component: EntityDetailPage,
          props: { detailKey: "payment-callback" },
          meta: { pageKey: "payments" },
        },
        {
          path: "billing/payments/reconciliation/:id",
          name: "reconciliation-detail",
          component: EntityDetailPage,
          props: { detailKey: "reconciliation" },
          meta: { pageKey: "payments" },
        },
        {
          path: "billing/invoices/:id",
          name: "invoice-detail",
          component: EntityDetailPage,
          props: { detailKey: "invoice" },
          meta: { pageKey: "invoices" },
        },
        {
          path: "ai/tasks/:id",
          name: "task-detail",
          component: EntityDetailPage,
          props: { detailKey: "task" },
          meta: { pageKey: "tasks" },
        },
        {
          path: "product/skills/:id",
          name: "skill-detail",
          component: EntityDetailPage,
          props: { detailKey: "skill" },
          meta: { pageKey: "skills" },
        },
        {
          path: "product/releases/:id",
          name: "release-detail",
          component: EntityDetailPage,
          props: { detailKey: "release" },
          meta: { pageKey: "releases" },
        },
        {
          path: "product/channels/bindings/:id",
          name: "chat-binding-detail",
          component: EntityDetailPage,
          props: { detailKey: "chat-binding" },
          meta: { pageKey: "channels" },
        },
        {
          path: "product/channels/tasks/:id",
          name: "chat-task-detail",
          component: EntityDetailPage,
          props: { detailKey: "chat-task" },
          meta: { pageKey: "channels" },
        },
        ...resourceRoutes,
      ],
    },
    { path: "/:pathMatch(.*)*", redirect: "/dashboard" },
  ],
});

router.beforeEach(async (to) => {
  const auth = useAuthStore();
  await auth.bootstrap();
  if (to.meta.public) return auth.authenticated ? "/dashboard" : true;
  if (!auth.authenticated) return { path: "/login", query: { redirect: to.fullPath } };
  return true;
});

export default router;
