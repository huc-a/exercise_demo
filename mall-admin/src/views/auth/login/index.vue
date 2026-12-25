<template>
  <main class="login-page">
    <div class="login-page__theme">
      <ThemeToggle />
    </div>
    <el-card class="login-card" shadow="always">
      <h1 class="login-card__title">菜牙商城后台</h1>
      <p class="login-card__subtitle">管理员登录</p>
      <el-alert
        v-if="loginError"
        class="login-card__error"
        type="error"
        :title="loginError"
        show-icon
        :closable="false"
        role="alert"
      />
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        size="large"
        aria-label="管理员登录表单"
        @submit.prevent="handleLogin"
      >
        <el-form-item label="账号" prop="username">
          <el-input
            v-model="form.username"
            placeholder="请输入管理员账号"
            autocomplete="username"
            :prefix-icon="User"
            clearable
            autofocus
          />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            autocomplete="current-password"
            :prefix-icon="Lock"
            show-password
          />
        </el-form-item>
        <el-button
          type="primary"
          native-type="submit"
          class="login-card__submit"
          :loading="loading"
          @click="handleLogin"
        >
          登录
        </el-button>
        <p class="login-card__note">仅限管理员账号登录</p>
      </el-form>
    </el-card>
  </main>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { Lock, User } from '@element-plus/icons-vue'
import ThemeToggle from '@/components/ThemeToggle.vue'
import { login } from './services'
import { errorStatus, isNetworkError } from '@/services/http'
import { clearAuth, setAuth } from '@/stores/auth'
import type { LoginRequest } from '@/types'

const router = useRouter()
const formRef = ref<FormInstance>()
const loading = ref<boolean>(false)
const loginError = ref<string>('')
const form = reactive<LoginRequest>({ username: '', password: '' })

const rules: FormRules<LoginRequest> = {
  username: [
    { required: true, message: '请输入账号', trigger: 'blur' },
    { pattern: /\S/, message: '请输入账号', trigger: 'blur' }
  ],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function handleLogin(): Promise<void> {
  if (loading.value) return
  loading.value = true
  loginError.value = ''
  try {
    const valid = await formRef.value?.validate().catch(() => false)
    if (!valid) return
    const data = await login({ username: form.username.trim(), password: form.password })
    // 后台只允许管理员进入：普通用户账号登录成功也要拦下
    if (data.user.role !== 'ADMIN') {
      clearAuth()
      loginError.value = '该账号无权限进入后台'
      return
    }
    setAuth(data.token, data.user)
    ElMessage.success(`欢迎回来，${data.user.nickname || data.user.username}`)
    await router.push('/dashboard')
  } catch (error) {
    // 登录失败统一提示，不区分账号不存在还是密码错误，避免泄露账号是否存在；
    // 429 为登录锁定，单独提示等待（同样不泄露账号信息）
    const status = errorStatus(error)
    if (isNetworkError(error)) loginError.value = '网络连接失败，请检查网络后重试'
    else if (status === 429) loginError.value = '登录尝试过多，账号已被临时锁定，请稍后再试'
    else if (status !== undefined && status >= 500) {
      loginError.value = '服务器开小差了，请稍后再试'
    } else loginError.value = '账号或密码错误，请重新输入'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped lang="scss" src="./styles/index.scss"></style>
