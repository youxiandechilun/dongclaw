import { computed, ref } from "vue";
import { defineStore } from "pinia";
import * as authApi from "@/api/modules/auth";
import { clearAccessToken, getAccessToken, setAccessToken } from "@/api/core/session";

export const useAuthStore = defineStore("admin-auth", () => {
  const administrator = ref<authApi.AdminSession | null>(null);
  const capabilityItems = ref<readonly authApi.Capability[]>([]);
  const dictionaryItems = ref<readonly authApi.Dictionary[]>([]);
  const bootstrapped = ref(false);

  const authenticated = computed(() => Boolean(administrator.value && getAccessToken()));
  const displayName = computed(() => administrator.value?.displayName ?? "管理员");

  async function applySession(session: authApi.AdminSession): Promise<void> {
    if (!session.accessToken) throw new Error("登录响应缺少访问令牌。");
    setAccessToken(session.accessToken);
    administrator.value = session;
    const [capabilities, dictionaries] = await Promise.all([authApi.capabilities(), authApi.dictionaries()]);
    capabilityItems.value = capabilities;
    dictionaryItems.value = dictionaries;
  }

  async function signIn(request: authApi.AdminLoginRequest): Promise<void> {
    await applySession(await authApi.login(request));
    bootstrapped.value = true;
  }

  async function bootstrap(): Promise<void> {
    if (bootstrapped.value) return;
    try {
      const session = getAccessToken() ? await authApi.currentAdministrator() : await authApi.refresh();
      await applySession(session);
    } catch {
      administrator.value = null;
      capabilityItems.value = [];
      dictionaryItems.value = [];
      clearAccessToken();
    } finally {
      bootstrapped.value = true;
    }
  }

  async function signOut(): Promise<void> {
    try {
      await authApi.logout();
    } finally {
      administrator.value = null;
      capabilityItems.value = [];
      dictionaryItems.value = [];
      clearAccessToken();
    }
  }

  function capabilityAvailable(key: string): boolean {
    return capabilityItems.value.find((item) => item.key === key)?.available ?? true;
  }

  function labelForCode(code: string): string {
    for (const dictionary of dictionaryItems.value) {
      const label = dictionary.entries?.find((entry) => entry.code === code)?.label;
      if (label) return label;
    }
    return code;
  }

  return {
    administrator,
    capabilityItems,
    dictionaryItems,
    bootstrapped,
    authenticated,
    displayName,
    signIn,
    bootstrap,
    signOut,
    capabilityAvailable,
    labelForCode,
  };
});
