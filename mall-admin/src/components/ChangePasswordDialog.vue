<template>
  <el-dialog
    v-model="visible"
    title="修改密码"
    width="min(440px, calc(100vw - 32px))"
    :close-on-click-modal="false"
    :before-close="handleBeforeClose"
    destroy-on-close
    @opened="focusFirst"
    @closed="restoreFocus"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="90px" @submit.prevent="handleSave">
      <el-form-item label="原密码" prop="oldPassword">
        <el-input
          ref="firstFieldRef"
          v-model="form.oldPassword"
          type="password"
          show-password
          autocomplete="current-password"
          placeholder="请输入原密码"
        />
      </el-form-item>
      <el-form-item label="新密码" prop="newPassword">
        <el-input
          v-model="form.newPassword"
          type="password"
          show-password
          autocomplete="new-password"
          placeholder="请输入新密码"
        />
        <p class="form-hint">至少 8 位，须包含字母和数字，且不能与原密码相同。</p>
      </el-form-item>
      <el-form-item label="确认新密码" prop="confirmPassword">
        <el-input
          v-model="form.confirmPassword"
          type="password"
          show-password
          autocomplete="new-password"
          placeholder="请再次输入新密码"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :disabled="saving" @click="requestClose">取消</el-button>
      <el-button type="primary" native-type="submit" :loading="saving" @click="handleSave">确认修改</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { changePassword } from '@/services/account'
import { useUnsavedGuard } from '@/composables/useUnsavedGuard'
import { useDialogFocus } from '@/composables/useDialogFocus'
import type { FocusableField } from '@/composables/useDialogFocus'

interface PasswordForm {
  oldPassword: string
  newPassword: string
  confirmPassword: string
}

const visible = ref<boolean>(false)
const saving = ref<boolean>(false)
const formRef = ref<FormInstance>()
const form = reactive<PasswordForm>({ oldPassword: '', newPassword: '', confirmPassword: '' })
const { markClean, confirmClose } = useUnsavedGuard(form)
const firstFieldRef = ref<FocusableField>()
const { captureTrigger, focusFirst, restoreFocus } = useDialogFocus(firstFieldRef)

/* 新密码改动后同步复检确认框，避免旧校验结果残留（非深监听） */
watch(
  () => form.newPassword,
  () => {
    if (form.confirmPassword) void formRef.value?.validateField('confirmPassword').catch(() => undefined)
  }
)

const rules: FormRules<PasswordForm> = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 8, message: '新密码至少 8 位', trigger: 'blur' },
    { pattern: /^(?=.*[A-Za-z])(?=.*\d).+$/, message: '新密码须包含字母和数字', trigger: 'blur' },
    {
      validator: (_rule, value: string, callback) => {
        if (value && value === form.oldPassword) callback(new Error('新密码不能与原密码相同'))
        else callback()
      },
      trigger: 'blur'
    }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (_rule, value: string, callback) => {
        if (value !== form.newPassword) callback(new Error('两次输入的新密码不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

function open(): void {
  form.oldPassword = ''
  form.newPassword = ''
  form.confirmPassword = ''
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
    await changePassword({ oldPassword: form.oldPassword, newPassword: form.newPassword })
    markClean()
    visible.value = false
    // 保持当前登录：token 仍有效，无需重新登录；下次登录请使用新密码
    ElMessage.success('密码修改成功，当前登录状态保持不变，下次登录请使用新密码')
  } catch {
    // 错误提示已由拦截器弹出（原密码错误等）
  } finally {
    saving.value = false
  }
}

defineExpose({ open })
</script>

<style scoped lang="scss" src="./styles/ChangePasswordDialog.scss"></style>
