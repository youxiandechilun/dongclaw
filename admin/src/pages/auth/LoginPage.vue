<script setup lang="ts">
import { reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { Lock, User } from "@element-plus/icons-vue";
import { ElMessage } from "element-plus";
import { describeError } from "@/api/core/errors";
import { useAuthStore } from "@/stores/auth";

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();
const submitting = ref(false);
const form = reactive({ username: "", password: "" });

async function submit(): Promise<void> {
  if (!form.username.trim() || !form.password) {
    ElMessage.warning("请输入管理员账户和密码。");
    return;
  }
  submitting.value = true;
  try {
    await auth.signIn({
      username: form.username.trim(),
      password: form.password,
    });
    const redirect = typeof route.query.redirect === "string" ? route.query.redirect : "/dashboard";
    await router.replace(redirect);
  } catch (error) {
    ElMessage.error(describeError(error));
  } finally {
    submitting.value = false;
  }
}
</script>

<template>
  <main class="login-page">
    <section class="login-story" aria-label="产品说明">
      <img src="/brand/dongclaw-logo.png" alt="dongclaw" class="login-mark" />
      <div>
        <p class="login-brand">dongclaw</p>
        <h1>把经营、服务与配置<br />放在同一张工作台上。</h1>
        <p class="login-story-copy">管理员后台与普通用户登录相互独立。这里仅展示业务元数据，不读取 U 盘中的会话正文和用户成果。</p>
      </div>
      <div class="login-trust"><span>真实接口</span><span>操作留痕</span><span>敏感值不回读</span></div>
    </section>

    <section class="login-panel">
      <div class="login-panel-brand">
        <img src="/brand/dongclaw-logo.png" alt="" />
        <span>dongclaw 管理后台</span>
      </div>
      <h2>管理员登录</h2>
      <p>使用独立管理员账户进入。连续失败可能触发临时锁定。</p>
      <el-form label-position="top" @submit.prevent="submit">
        <el-form-item label="管理员账户">
          <el-input v-model="form.username" :prefix-icon="User" autocomplete="username" placeholder="请输入账户" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" :prefix-icon="Lock" type="password" show-password autocomplete="current-password" placeholder="请输入密码" @keyup.enter="submit" />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="submitting" class="login-submit">登录后台</el-button>
      </el-form>
      <p class="login-footnote">登录即表示本次访问将按照后台安全策略记录登录事件和操作日志。</p>
    </section>
  </main>
</template>
