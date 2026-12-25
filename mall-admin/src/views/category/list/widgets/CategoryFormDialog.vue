<template>
  <el-dialog
    v-model="visible"
    :title="form.id ? '编辑分类' : '新增分类'"
    width="min(440px, calc(100vw - 32px))"
    :close-on-click-modal="false"
    :before-close="handleBeforeClose"
    destroy-on-close
    @opened="focusFirst"
    @closed="restoreFocus"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="80px" @submit.prevent="handleSave">
      <el-form-item label="名称" prop="name">
        <el-input ref="firstFieldRef" v-model="form.name" placeholder="分类名称" maxlength="50" show-word-limit />
      </el-form-item>
      <el-form-item label="排序">
        <el-input-number v-model="form.sort" :precision="0" controls-position="right" class="form-number" />
        <span class="form-tip">数字越小越靠前</span>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :disabled="saving" @click="requestClose">取消</el-button>
      <el-button type="primary" native-type="submit" :loading="saving" @click="handleSave">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { createCategory, updateCategory } from '../services'
import { useUnsavedGuard } from '@/composables/useUnsavedGuard'
import { useDialogFocus } from '@/composables/useDialogFocus'
import type { FocusableField } from '@/composables/useDialogFocus'
import type { Category, CategoryPayload } from '@/types'

interface CategoryForm {
  id: number | null
  name: string
  sort: number
}

const emit = defineEmits<{ saved: [] }>()

const visible = ref<boolean>(false)
const saving = ref<boolean>(false)
const formRef = ref<FormInstance>()
const form = reactive<CategoryForm>({ id: null, name: '', sort: 0 })
const { markClean, confirmClose } = useUnsavedGuard(form)
const firstFieldRef = ref<FocusableField>()
const { captureTrigger, focusFirst, restoreFocus } = useDialogFocus(firstFieldRef)

const rules: FormRules<CategoryForm> = {
  name: [
    { required: true, message: '请输入分类名称', trigger: 'blur' },
    { pattern: /\S/, message: '分类名称不能全为空格', trigger: 'blur' }
  ]
}

function openCreate(nextSort: number): void {
  Object.assign(form, { id: null, name: '', sort: nextSort } satisfies CategoryForm)
  markClean()
  captureTrigger()
  visible.value = true
}

function openEdit(row: Category): void {
  Object.assign(form, {
    id: row.id,
    name: row.name,
    sort: row.sort ?? 0
  } satisfies CategoryForm)
  markClean()
  captureTrigger()
  visible.value = true
}

async function requestClose(): Promise<void> {
  if (saving.value) return
  if (await confirmClose()) visible.value = false
}

function handleBeforeClose(done: () => void): void {
  if (saving.value) return
  void confirmClose().then((allow) => {
    if (allow) done()
  })
}

async function handleSave(): Promise<void> {
  if (saving.value) return
  saving.value = true
  try {
    const valid = await formRef.value?.validate().catch(() => false)
    if (!valid) return
    const payload: CategoryPayload = { name: form.name.trim(), sort: form.sort }
    if (form.id) {
      await updateCategory(form.id, payload)
      ElMessage.success('分类已更新')
    } else {
      await createCategory(payload)
      ElMessage.success('分类已新增')
    }
    markClean()
    visible.value = false
    emit('saved')
  } catch {
    // 错误提示已由拦截器弹出，弹窗保留供修正
  } finally {
    saving.value = false
  }
}

defineExpose({ openCreate, openEdit })
</script>

<style scoped lang="scss" src="../styles/CategoryFormDialog.scss"></style>
