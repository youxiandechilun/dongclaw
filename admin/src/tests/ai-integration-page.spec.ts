import { createPinia } from "pinia";
import { flushPromises, mount, type VueWrapper } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { defineComponent } from "vue";
import AiIntegrationPage from "@/pages/ai-services/AiIntegrationPage.vue";
import type { AiIntegrationSummary, AiProviderDefinition } from "@/api/modules/ai-integrations";

const apiMocks = vi.hoisted(() => ({
  listAiProviders: vi.fn(),
  listAiIntegrations: vi.fn(),
  createAiIntegration: vi.fn(),
  synchronizeAiIntegration: vi.fn(),
}));

vi.mock("vue-router", () => ({ useRouter: () => ({ push: vi.fn() }) }));
vi.mock("@/api/modules/ai-integrations", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/api/modules/ai-integrations")>()),
  ...apiMocks,
}));

const providers: readonly AiProviderDefinition[] = [
  {
    code: "VOLCENGINE_ARK",
    displayName: "火山方舟",
    description: "预设服务",
    defaultBaseUri: "https://ark.cn-beijing.volces.com/api/v3/",
    baseUriEditable: false,
    validationModelRequired: false,
    defaultValidationModel: "doubao-seed-1-6",
  },
  {
    code: "OPENAI_COMPATIBLE",
    displayName: "OpenAI 兼容服务",
    description: "自定义服务",
    defaultBaseUri: "",
    baseUriEditable: true,
    validationModelRequired: true,
  },
];

const integrations: readonly AiIntegrationSummary[] = [
  { integrationId: "active-1", providerCode: "VOLCENGINE_ARK", providerName: "火山方舟", displayName: "生产服务", status: "ACTIVE", baseUri: "https://ark.cn-beijing.volces.com/api/v3/" },
  { integrationId: "error-1", providerCode: "OPENAI_COMPATIBLE", providerName: "兼容服务", displayName: "异常服务", status: "ERROR", baseUri: "https://models.example.com/v1/" },
];

async function renderPage(): Promise<VueWrapper> {
  const wrapper = mount(AiIntegrationPage, {
    global: {
      plugins: [createPinia()],
      stubs: {
        ElAlert: defineComponent({ props: { title: String }, template: '<div role="alert">{{ title }}<slot /></div>' }),
        ElButton: defineComponent({ inheritAttrs: false, props: { disabled: Boolean, loading: Boolean }, emits: ["click"], template: '<button v-bind="$attrs" :disabled="disabled || loading" @click="$emit(\'click\')"><slot /></button>' }),
        ElCollapse: defineComponent({ inheritAttrs: false, template: '<div v-bind="$attrs"><slot /></div>' }),
        ElCollapseItem: defineComponent({ template: '<div><slot /></div>' }),
        ElIcon: defineComponent({ template: '<i><slot /></i>' }),
        ElInput: defineComponent({
          inheritAttrs: false,
          props: { modelValue: { type: String, default: "" }, disabled: Boolean, readonly: Boolean, type: String },
          emits: ["update:modelValue", "input"],
          template: '<label v-bind="$attrs"><input :value="modelValue" :disabled="disabled" :readonly="readonly" :type="type || \'text\'" @input="$emit(\'update:modelValue\', $event.target.value); $emit(\'input\', $event.target.value)" /></label>',
        }),
        ElSwitch: defineComponent({ props: { modelValue: Boolean, disabled: Boolean }, emits: ["update:modelValue"], template: '<input type="checkbox" :checked="modelValue" :disabled="disabled" @change="$emit(\'update:modelValue\', $event.target.checked)" />' }),
        ElTag: defineComponent({ template: "<span><slot /></span>" }),
      },
    },
  });
  await flushPromises();
  return wrapper;
}

beforeEach(() => {
  apiMocks.listAiProviders.mockReset().mockResolvedValue(providers);
  apiMocks.listAiIntegrations.mockReset().mockResolvedValue(integrations);
  apiMocks.createAiIntegration.mockReset().mockResolvedValue({ models: [{ modelId: "model-1", displayName: "测试模型", capabilities: ["TEXT"] }], warnings: [] });
  apiMocks.synchronizeAiIntegration.mockReset().mockResolvedValue({ models: [], warnings: [] });
});

afterEach(() => vi.clearAllMocks());

describe("AI 服务一键接入页面", () => {
  it("服务商目录加载失败时不允许提交密钥，并提供重新加载入口", async () => {
    apiMocks.listAiProviders.mockRejectedValueOnce(new Error("目录不可用"));
    const wrapper = await renderPage();

    expect(wrapper.text()).toContain("目录不可用");
    expect(wrapper.text()).toContain("重新加载");
    expect(wrapper.text()).not.toContain("还没有接入 AI 服务");
    expect(wrapper.get('[data-testid="connect"]').attributes("disabled")).toBeDefined();
    expect(apiMocks.createAiIntegration).not.toHaveBeenCalled();
  });

  it("选择兼容服务后展开必填高级选项", async () => {
    const wrapper = await renderPage();
    await wrapper.get('[data-testid="provider-OPENAI_COMPATIBLE"]').trigger("click");
    await flushPromises();

    expect(wrapper.get(".advanced-fields").attributes("data-expanded")).toBe("true");
    expect(wrapper.get('[data-testid="base-uri"] input').attributes("disabled")).toBeUndefined();
    expect(wrapper.get('[data-testid="validation-model"] input').attributes("disabled")).toBeUndefined();
  });

  it("只允许生效中的服务同步，并区分同步结果文案", async () => {
    const wrapper = await renderPage();

    expect(wrapper.get('[data-testid="synchronize-error-1"]').attributes("disabled")).toBeDefined();
    await wrapper.get('[data-testid="synchronize-active-1"]').trigger("click");
    await flushPromises();

    expect(apiMocks.synchronizeAiIntegration).toHaveBeenCalledWith("active-1");
    expect(wrapper.get('[data-testid="operation-result"]').text()).toContain("模型同步完成");
    expect(wrapper.get('[data-testid="operation-result"]').text()).toContain("模型目录已经是最新版本");
  });

  it("接入成功后清空 API Key，失败时保留以便修正重试", async () => {
    const wrapper = await renderPage();
    const apiKey = wrapper.get('[data-testid="api-key"] input');
    await apiKey.setValue("secret-success");
    await wrapper.get("form").trigger("submit");
    await flushPromises();

    expect(apiMocks.createAiIntegration).toHaveBeenCalledOnce();
    expect((apiKey.element as HTMLInputElement).value).toBe("");
    expect(wrapper.get('[data-testid="operation-result"]').text()).toContain("接入完成");

    apiMocks.createAiIntegration.mockRejectedValueOnce(new Error("鉴权失败"));
    await apiKey.setValue("secret-retry");
    await wrapper.get("form").trigger("submit");
    await flushPromises();

    expect((apiKey.element as HTMLInputElement).value).toBe("secret-retry");
  });
});
