<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import AuthShell from '@/components/AuthShell.vue'
import { register } from './services'
import { setLogin } from '@/stores/session'
import { safeRedirectPath } from '@/utils/redirect'

const route = useRoute()
const router = useRouter()
const formRef = ref<FormInstance | null>(null)
const submitting = ref(false)
const form = reactive({ username: '', password: '', confirmPassword: '', nickname: '' })

// 与后端一致：用户名 3-20 位字母数字下划线，密码 ≥8 位含字母数字
const rules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    {
      pattern: /^[A-Za-z0-9_]{3,20}$/,
      message: '用户名需为 3-20 位字母、数字或下划线',
      trigger: 'blur'
    }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    {
      pattern: /^(?=.*[A-Za-z])(?=.*\d).{8,}$/,
      message: '密码至少 8 位，且需同时包含字母和数字',
      trigger: 'blur'
    }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== form.password) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ],
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }]
}

// 密码改动后若确认密码已填，立即复检，避免旧校验结果残留
watch(
  () => form.password,
  () => {
    if (form.confirmPassword) formRef.value?.validateField('confirmPassword', () => undefined)
  }
)

async function submit(): Promise<void> {
  if (submitting.value) return
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    const data = await register({
      username: form.username.trim(),
      password: form.password,
      nickname: form.nickname.trim()
    })
    setLogin(data.token, data.user)
    ElMessage.success('注册成功，已自动登录')
    void router.push(safeRedirectPath(route.query.redirect))
  } catch {
    // 错误已由拦截器提示（如用户名已被占用）
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <AuthShell title="注册菜牙商城">
    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
      @keyup.enter="submit"
    >
      <el-form-item label="用户名" prop="username">
        <el-input
          v-model="form.username"
          placeholder="3-20 位字母、数字或下划线"
          size="large"
          clearable
          maxlength="20"
          autocomplete="username"
        />
      </el-form-item>
      <el-form-item label="昵称" prop="nickname">
        <el-input
          v-model="form.nickname"
          placeholder="显示在页面上的名字"
          size="large"
          clearable
          autocomplete="nickname"
        />
      </el-form-item>
      <el-form-item label="密码" prop="password">
        <el-input
          v-model="form.password"
          type="password"
          show-password
          placeholder="至少 8 位，含字母和数字"
          size="large"
          autocomplete="new-password"
          aria-describedby="register-password-hint"
        />
        <p id="register-password-hint" class="field-hint">
          密码至少 8 位，且需同时包含字母和数字
        </p>
      </el-form-item>
      <el-form-item label="确认密码" prop="confirmPassword">
        <el-input
          v-model="form.confirmPassword"
          type="password"
          show-password
          placeholder="再输入一次密码"
          size="large"
          autocomplete="new-password"
        />
      </el-form-item>
      <el-button
        type="primary"
        size="large"
        class="submit-btn"
        :loading="submitting"
        :disabled="submitting"
        @click="submit"
      >
        {{ submitting ? '注册中…' : '注册' }}
      </el-button>
    </el-form>
    <div class="auth-footer">
      已有账号？
      <router-link :to="{ path: '/login', query: route.query }">去登录</router-link>
    </div>
  </AuthShell>
</template>

<style scoped lang="scss" src="./styles/index.scss"></style>
