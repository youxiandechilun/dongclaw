<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { Bell, Coin, Connection, DataAnalysis, Expand, Fold, Grid, Monitor, Operation, Refresh, Search, Setting, SwitchButton, User } from "@element-plus/icons-vue";
import { ElMessage, ElMessageBox } from "element-plus";
import { describeError } from "@/api/core/errors";
import { logoutOthers } from "@/api/modules/auth";
import { findNavigationGroup, findNavigationItem, navigation, type PageKey } from "@/config/navigation";
import { navigationIconMap } from "@/config/navigation-icons";
import { useAuthStore } from "@/stores/auth";

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();
const collapsed = ref(false);
const backendOnline = ref(false);
const refreshing = ref(false);
const refreshedAt = ref<Date | null>(null);
const searchKeyword = ref("");
const searchScope = ref<PageKey>("users");
let statusTimer: number | undefined;

const pageKey = computed(() => (route.meta.pageKey as PageKey | undefined) ?? "dashboard");
const currentItem = computed(() => findNavigationItem(pageKey.value));
const currentGroup = computed(() => findNavigationGroup(pageKey.value));
const menuIndex = computed(() => currentItem.value?.path ?? "/dashboard");
const breadcrumb = computed(() => [currentGroup.value?.label, currentItem.value?.label].filter(Boolean));

const iconMap = {
  data: DataAnalysis,
  billing: Coin,
  ai: Connection,
  product: Grid,
  system: Setting,
};

async function checkBackend(): Promise<void> {
  try {
    const response = await fetch("/api/v1/health", {
      headers: { Accept: "application/json" },
    });
    backendOnline.value = response.ok;
  } catch {
    backendOnline.value = false;
  }
}

async function refreshPage(): Promise<void> {
  refreshing.value = true;
  window.dispatchEvent(new CustomEvent("dongclaw:refresh-page"));
  await checkBackend();
  refreshedAt.value = new Date();
  window.setTimeout(() => {
    refreshing.value = false;
  }, 420);
}

async function search(): Promise<void> {
  const keyword = searchKeyword.value.trim();
  if (!keyword) {
    ElMessage.warning("请输入要查找的编号或联系方式。");
    return;
  }
  const target = findNavigationItem(searchScope.value);
  if (!target) return;
  await router.push({ path: target.path, query: { keyword } });
}

async function signOut(): Promise<void> {
  await auth.signOut();
  await router.replace("/login");
}

async function signOutOthers(): Promise<void> {
  try {
    await ElMessageBox.confirm("其他设备上的管理员登录将立即失效，本次登录保持不变。", "退出其他登录", {
      confirmButtonText: "确认退出",
      cancelButtonText: "取消",
      type: "warning",
    });
    await logoutOthers();
    ElMessage.success("其他管理员登录已退出。");
  } catch (error) {
    if (error !== "cancel" && error !== "close") ElMessage.error(describeError(error));
  }
}

onMounted(() => {
  void checkBackend();
  statusTimer = window.setInterval(checkBackend, 30_000);
});

onBeforeUnmount(() => {
  if (statusTimer !== undefined) window.clearInterval(statusTimer);
});
</script>

<template>
  <div class="admin-shell" :class="{ 'is-collapsed': collapsed }">
    <aside class="sidebar">
      <button class="side-brand" type="button" aria-label="返回经营仪表盘" @click="router.push('/dashboard')">
        <img src="/brand/dongclaw-logo.png" alt="" />
        <span v-show="!collapsed">dongclaw</span>
      </button>

      <el-scrollbar class="side-scroll">
        <el-menu :default-active="menuIndex" :collapse="collapsed" :collapse-transition="false" router unique-opened>
          <el-sub-menu v-for="group in navigation" :key="group.key" :index="group.key">
            <template #title>
              <el-icon><component :is="iconMap[group.icon]" /></el-icon>
              <span>{{ group.label }}</span>
            </template>
            <el-menu-item v-for="item in group.items" :key="item.key" :index="item.path">
              <el-icon><component :is="navigationIconMap[item.icon]" /></el-icon>
              <span>{{ item.label }}</span>
              <span v-if="item.capability && !auth.capabilityAvailable(item.capability)" class="menu-unavailable">未开放</span>
            </el-menu-item>
          </el-sub-menu>
        </el-menu>
      </el-scrollbar>

      <footer class="side-footer">
        <span class="connection-dot" :class="{ online: backendOnline }" />
        <span v-show="!collapsed">{{ backendOnline ? "后端已连接" : "后端连接中断" }} · admin-ui 0.1.0</span>
      </footer>
    </aside>

    <section class="workspace">
      <header class="topbar">
        <el-button class="quiet-icon" circle :aria-label="collapsed ? '展开导航' : '折叠导航'" @click="collapsed = !collapsed">
          <el-icon><Expand v-if="collapsed" /><Fold v-else /></el-icon>
        </el-button>
        <el-breadcrumb separator="/"
          ><el-breadcrumb-item v-for="item in breadcrumb" :key="item">{{ item }}</el-breadcrumb-item></el-breadcrumb
        >

        <div class="global-search" role="search">
          <el-select v-model="searchScope" class="search-scope" aria-label="搜索范围">
            <el-option label="用户" value="users" /><el-option label="充值订单" value="orders" /> <el-option label="积分流水" value="points" /><el-option
              label="AI 任务"
              value="tasks"
            />
            <el-option label="Skill" value="skills" />
          </el-select>
          <el-input v-model="searchKeyword" :prefix-icon="Search" clearable placeholder="编号、手机号或邮箱" @keyup.enter="search" />
        </div>

        <span class="top-meta">今日</span>
        <el-tooltip :content="refreshedAt ? `最近刷新 ${refreshedAt.toLocaleTimeString('zh-CN')}` : '刷新当前数据'">
          <el-button class="quiet-icon" circle :loading="refreshing" aria-label="刷新当前数据" @click="refreshPage"
            ><el-icon><Refresh /></el-icon
          ></el-button>
        </el-tooltip>
        <el-button class="quiet-icon alert-button" circle aria-label="查看异常中心" @click="router.push('/exceptions')"
          ><el-icon><Bell /></el-icon
        ></el-button>

        <el-dropdown trigger="click">
          <button class="admin-account" type="button">
            <span class="admin-avatar"><User /></span><span>{{ auth.displayName }}</span>
          </button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item disabled
                ><el-icon><Operation /></el-icon>{{ auth.administrator?.administratorId }}</el-dropdown-item
              >
              <el-dropdown-item @click="router.push('/system/operation-logs')"
                ><el-icon><Monitor /></el-icon>查看操作记录</el-dropdown-item
              >
              <el-dropdown-item @click="signOutOthers"
                ><el-icon><SwitchButton /></el-icon>退出其他登录</el-dropdown-item
              >
              <el-dropdown-item divided @click="signOut"
                ><el-icon><SwitchButton /></el-icon>退出当前登录</el-dropdown-item
              >
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </header>

      <main class="main-content" tabindex="-1"><RouterView /></main>
    </section>
  </div>
</template>
