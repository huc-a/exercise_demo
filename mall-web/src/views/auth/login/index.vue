<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import AuthShell from '@/components/AuthShell.vue'
import { login } from './services'
import { setLogin } from '@/stores/session'
import { safeRedirectPath } from '@/utils/redirect'

const route = useRoute()
const router = useRouter()
const formRef = ref<FormInstance | null>(null)
const submitting = ref(false)
const form = reactive({ username: '', password: '' })

const rules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function submit(): Promise<void> {
  if (submitting.value) return
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    const data = await login({ username: form.username.trim(), password: form.password })
    setLogin(data.token, data.user)
    ElMessage.success(`欢迎回来，${data.user.nickname || data.user.username}`)
    // 登录前想去的页面优先（只允许站内路径，防开放重定向），否则回首页
    void router.push(safeRedirectPath(route.query.redirect))
  } catch {
    // 错误已由拦截器提示（如用户名或密码错误、429 登录锁定）
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <AuthShell title="登录菜牙商城">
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
          placeholder="请输入用户名"
          size="large"
          clearable
          autocomplete="username"
        />
      </el-form-item>
      <el-form-item label="密码" prop="password">
        <el-input
          v-model="form.password"
          type="password"
          show-password
          placeholder="请输入密码"
          size="large"
          autocomplete="current-password"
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
        {{ submitting ? '登录中…' : '登录' }}
      </el-button>
    </el-form>
    <div class="auth-footer">
      还没有账号？
      <router-link :to="{ path: '/register', query: route.query }">去注册</router-link>
    </div>
  </AuthShell>
</template>

<style scoped lang="scss" src="./styles/index.scss"></style>
