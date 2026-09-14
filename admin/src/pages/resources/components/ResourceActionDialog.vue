<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from "vue";
import { ElMessage } from "element-plus";
import { Delete, Plus, UploadFilled } from "@element-plus/icons-vue";
import { describeError } from "@/api/core/errors";
import { createActionValues, mergeActionValues } from "@/utils/idempotency";
import type { DisplayRow, ResourceAction, ResourceActionOption } from "../display";
import {
  apiFieldErrors,
  confirmationText,
  missingFieldErrors,
  optionLoadMessage,
  optionsWithSavedValues,
} from "./resource-action-dialog";
import "./resource-action-dialog.css";

const props = defineProps<{
  readonly modelValue: boolean;
  readonly action: ResourceAction | null;
  readonly row?: DisplayRow;
}>();
const emit = defineEmits<{
  "update:modelValue": [value: boolean];
  success: [];
}>();

const values = ref(new Map<string, string>());
const files = ref(new Map<string, File>());
const previews = ref(new Map<string, string>());
const optionSets = ref(new Map<string, readonly ResourceActionOption[]>());
const optionErrors = ref(new Map<string, unknown>());
const repeatableSlots = ref(new Map<string, readonly number[]>());
let nextSlotId = 1;
const fieldErrors = ref(new Map<string, string>());
const confirmation = ref("");
const confirmationError = ref("");
const formError = ref("");
const submitting = ref(false);
const preparing = ref(false);

function close(): void {
  emit("update:modelValue", false);
}

function updateValue(key: string, value: string): void {
  const next = new Map(values.value);
  next.set(key, value);
  values.value = next;
  clearFieldError(key);
}

function updateFile(storageKey: string, fieldKey: string, event: Event): void {
  const input = event.target;
  if (!(input instanceof HTMLInputElement)) return;
  const file = input.files?.[0];
  const next = new Map(files.value);
  revokePreview(storageKey);
  if (file) {
    next.set(storageKey, file);
    if (file.type.startsWith("image/")) {
      const nextPreviews = new Map(previews.value);
      nextPreviews.set(storageKey, URL.createObjectURL(file));
      previews.value = nextPreviews;
    }
  } else next.delete(storageKey);
  files.value = next;
  clearFieldError(fieldKey);
}

function revokePreview(key: string): void {
  const url = previews.value.get(key);
  if (url) URL.revokeObjectURL(url);
  const next = new Map(previews.value);
  next.delete(key);
  previews.value = next;
}

function removeFile(storageKey: string, fieldKey = storageKey): void {
  revokePreview(storageKey);
  const next = new Map(files.value);
  next.delete(storageKey);
  files.value = next;
  clearFieldError(fieldKey);
}

function fileSlotKey(fieldKey: string, slotId: number): string {
  return `${fieldKey}::${slotId}`;
}

function slotsFor(fieldKey: string): readonly number[] {
  return repeatableSlots.value.get(fieldKey) ?? [0];
}

function addFileSlot(fieldKey: string, maxFiles = 20): void {
  const current = slotsFor(fieldKey);
  if (current.length >= maxFiles) return;
  const next = new Map(repeatableSlots.value);
  next.set(fieldKey, [...current, nextSlotId++]);
  repeatableSlots.value = next;
  clearFieldError(fieldKey);
}

function deleteFileSlot(fieldKey: string, slotId: number, minFiles = 1): void {
  const current = slotsFor(fieldKey);
  if (current.length <= minFiles) return;
  removeFile(fileSlotKey(fieldKey, slotId), fieldKey);
  const next = new Map(repeatableSlots.value);
  next.set(fieldKey, current.filter((item) => item !== slotId));
  repeatableSlots.value = next;
}

function clearFieldError(key: string): void {
  if (!fieldErrors.value.has(key)) return;
  const next = new Map(fieldErrors.value);
  next.delete(key);
  fieldErrors.value = next;
}

function clearFiles(): void {
  previews.value.forEach((url) => URL.revokeObjectURL(url));
  previews.value = new Map();
  files.value = new Map();
}

function fileSize(file: File): string {
  if (file.size < 1024) return `${file.size} B`;
  if (file.size < 1024 * 1024) return `${(file.size / 1024).toFixed(1)} KB`;
  return `${(file.size / 1024 / 1024).toFixed(1)} MB`;
}

function fieldOptions(key: string, fallback?: readonly ResourceActionOption[], multiple?: boolean): readonly ResourceActionOption[] {
  return optionsWithSavedValues(optionSets.value.get(key) ?? fallback ?? [], values.value.get(key) ?? "", multiple);
}

const expectedConfirmation = computed(() => confirmationText(props.action, props.row));

function selectValue(key: string, multiple?: boolean): string | string[] {
  const value = values.value.get(key) ?? "";
  return multiple ? value.split("\n").filter(Boolean) : value;
}

function updateSelectValue(key: string, value: string | string[]): void {
  updateValue(key, Array.isArray(value) ? value.join("\n") : value);
}

async function prepare(): Promise<void> {
  const action = props.action;
  if (!props.modelValue || !action) return;
  confirmation.value = "";
  confirmationError.value = "";
  formError.value = "";
  fieldErrors.value = new Map();
  clearFiles();
  optionSets.value = new Map();
  optionErrors.value = new Map();
  nextSlotId = 1;
  repeatableSlots.value = new Map(action.fields
    .filter((field) => field.type === "file" && field.repeatable)
    .map((field) => [field.key, [0]] as const));
  values.value = createActionValues(action.fields.map((field) => [field.key, field.type === "switch" ? "false" : ""] as const));
  preparing.value = true;
  try {
    const loadedOptions = await Promise.all(action.fields.map(async (field) => {
      try {
        return [field.key, field.loadOptions ? await field.loadOptions() : field.options ?? [], undefined] as const;
      } catch (reason) {
        return [field.key, [], reason] as const;
      }
    }));
    optionSets.value = new Map(loadedOptions.map(([key, options]) => [key, options]));
    optionErrors.value = new Map(loadedOptions.filter(([, , reason]) => reason).map(([key, , reason]) => [key, reason]));
    if (action.initialValues) values.value = mergeActionValues(values.value, await action.initialValues(props.row));
  } catch (reason) {
    formError.value = describeError(reason);
  } finally {
    preparing.value = false;
  }
}

async function execute(): Promise<void> {
  const action = props.action;
  if (!action) return;
  formError.value = "";
  fieldErrors.value = new Map(missingFieldErrors(action, values.value, files.value));
  if (fieldErrors.value.size) {
    formError.value = "请检查标红的必填项后再提交。";
    return;
  }
  if (expectedConfirmation.value && confirmation.value.trim() !== expectedConfirmation.value) {
    confirmationError.value = `输入不匹配，请完整输入“${expectedConfirmation.value}”。`;
    return;
  }
  submitting.value = true;
  try {
    await action.execute(values.value, props.row, files.value);
    ElMessage.success(`${action.label}已执行。`);
    values.value = new Map();
    clearFiles();
    close();
    emit("success");
  } catch (reason) {
    fieldErrors.value = new Map(apiFieldErrors(reason, action.fields));
    formError.value = describeError(reason);
    if (!fieldErrors.value.size) ElMessage.error(formError.value);
  } finally {
    submitting.value = false;
  }
}

function updateConfirmation(value: string): void {
  confirmation.value = value;
  confirmationError.value = "";
}

watch(() => [props.modelValue, props.action, props.row] as const, prepare);
onBeforeUnmount(clearFiles);
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    :title="action?.label"
    width="min(760px, calc(100vw - 32px))"
    :close-on-click-modal="false"
    destroy-on-close
    @update:model-value="(value: boolean) => emit('update:modelValue', value)"
  >
    <div v-loading="preparing" class="action-dialog__body">
      <el-alert :title="action?.description" type="warning" :closable="false" show-icon />
      <p class="action-recovery"><strong>恢复路径：</strong>{{ action?.recovery }}</p>
      <el-alert v-if="formError" :title="formError" type="error" :closable="false" show-icon class="action-form-error" />
      <el-form label-position="top" class="action-form">
        <el-form-item
          v-for="field in action?.fields"
          :key="field.key"
          :label="field.label"
          :required="field.required"
          :error="fieldErrors.get(field.key)"
          :class="{ 'action-form__wide': field.type === 'file' || field.type === 'textarea' }"
        >
          <div v-if="field.type === 'file'" class="file-picker">
            <template v-if="field.repeatable">
              <div v-for="(slotId, index) in slotsFor(field.key)" :key="slotId" class="repeatable-file">
                <div class="repeatable-file__heading">
                  <strong>Skill {{ index + 1 }}</strong>
                  <el-button
                    v-if="slotsFor(field.key).length > (field.minFiles ?? 1)"
                    text type="danger" :icon="Delete"
                    @click="deleteFileSlot(field.key, slotId, field.minFiles)"
                  >删除此项</el-button>
                </div>
                <div v-if="files.get(fileSlotKey(field.key, slotId))" class="file-picker__selection">
                  <el-icon class="file-picker__icon"><UploadFilled /></el-icon>
                  <div class="file-picker__meta">
                    <strong>{{ files.get(fileSlotKey(field.key, slotId))?.name }}</strong>
                    <span>{{ fileSize(files.get(fileSlotKey(field.key, slotId))!) }}</span>
                  </div>
                  <el-button text type="danger" :icon="Delete" @click="removeFile(fileSlotKey(field.key, slotId), field.key)">移除文件</el-button>
                </div>
                <label class="file-picker__button">
                  <el-icon><UploadFilled /></el-icon>
                  <span>{{ files.has(fileSlotKey(field.key, slotId)) ? "更换 SKILL.md" : field.placeholder }}</span>
                  <input type="file" :accept="field.accept" @change="(event) => updateFile(fileSlotKey(field.key, slotId), field.key, event)" />
                </label>
              </div>
              <el-button
                class="repeatable-file__add" :icon="Plus"
                :disabled="slotsFor(field.key).length >= (field.maxFiles ?? 20)"
                @click="addFileSlot(field.key, field.maxFiles)"
              >添加一个 Skill</el-button>
            </template>
            <template v-else>
              <div v-if="files.get(field.key)" class="file-picker__selection">
                <img v-if="previews.get(field.key)" :src="previews.get(field.key)" :alt="files.get(field.key)?.name" />
                <el-icon v-else class="file-picker__icon"><UploadFilled /></el-icon>
                <div class="file-picker__meta">
                  <strong>{{ files.get(field.key)?.name }}</strong>
                  <span>{{ fileSize(files.get(field.key)!) }}</span>
                </div>
                <el-button text type="danger" :icon="Delete" @click="removeFile(field.key)">移除</el-button>
              </div>
              <label class="file-picker__button">
                <el-icon><UploadFilled /></el-icon>
                <span>{{ files.has(field.key) ? "更换文件" : field.placeholder }}</span>
                <input type="file" :accept="field.accept" @change="(event) => updateFile(field.key, field.key, event)" />
              </label>
            </template>
          </div>
          <el-select
            v-else-if="field.type === 'select'"
            :model-value="selectValue(field.key, field.multiple)"
            :placeholder="field.placeholder"
            :multiple="field.multiple"
            @update:model-value="(value: string | string[]) => updateSelectValue(field.key, value)"
          >
            <el-option v-for="option in fieldOptions(field.key, field.options, field.multiple)" :key="option.value" :label="option.label" :value="option.value">
              <span>{{ option.label }}</span>
              <small v-if="option.description" class="option-description">{{ option.description }}</small>
            </el-option>
            <template #empty>
              <p class="select-empty" role="status">{{ optionLoadMessage(field, optionErrors.get(field.key)) }}</p>
            </template>
          </el-select>
          <el-switch
            v-else-if="field.type === 'switch'"
            :model-value="values.get(field.key) === 'true'"
            @update:model-value="(value: boolean) => updateValue(field.key, String(value))"
          />
          <el-date-picker
            v-else-if="field.type === 'date'"
            :model-value="values.get(field.key)"
            type="date"
            value-format="YYYY-MM-DD"
            :placeholder="field.placeholder"
            @update:model-value="(value: string) => updateValue(field.key, value ?? '')"
          />
          <el-input
            v-else
            :model-value="values.get(field.key)"
            :type="field.type === 'textarea' ? 'textarea' : field.type === 'password' ? 'password' : 'text'"
            :show-password="field.type === 'password'"
            :inputmode="field.type === 'number' ? 'decimal' : undefined"
            :rows="field.type === 'textarea' ? 4 : undefined"
            :disabled="field.readonly"
            :placeholder="field.placeholder"
            @update:model-value="(value: string) => updateValue(field.key, value)"
          />
          <p v-if="field.help" class="field-help">{{ field.help }}</p>
        </el-form-item>
        <el-form-item v-if="expectedConfirmation" label="二次确认" required class="action-form__wide" :error="confirmationError">
          <el-input
            :model-value="confirmation"
            :placeholder="`请输入 ${expectedConfirmation}`"
            @update:model-value="updateConfirmation"
          />
          <p class="confirm-hint">
            请输入 <span>{{ expectedConfirmation }}</span> 确认执行当前操作。
          </p>
        </el-form-item>
      </el-form>
    </div>
    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button :type="action?.tone" :loading="submitting" :disabled="preparing" @click="execute">确认执行</el-button>
    </template>
  </el-dialog>
</template>
