<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, type Component } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Bell, List, Location, Star, SwitchButton, Ticket } from '@element-plus/icons-vue'
import ErrorState from '@/components/ErrorState.vue'
import EntryCard from './widgets/EntryCard.vue'
import { fetchProfile } from './services'
import { isRequestCanceled } from '@/services/http'
import { clearLogin, session } from '@/stores/session'
import { formatTime } from '@/utils/format'
import type { Profile } from '@/types'

const router = useRouter()
const profile = ref<Profile | null>(null)
const loading = ref(false)
const loadError = ref(false)
let controller: AbortController | null = null

// 接口未返回前先用登录态兜底展示，避免页面空白
const displayName = computed<string>(() => {
  const user = profile.value ?? session.user
  return user?.nickname || user?.username || '未登录'
})
const avatarLetter = computed<string>(() => displayName.value.charAt(0).toUpperCase())
const roleLabel = computed<string>(() => {
  const role = (profile.value ?? session.user)?.role ?? ''
  if (role === 'ADMIN') return '管理员'
  if (role === 'USER') return '普通用户'
  return role || '会员'
})

interface Entry {
  to: string
  label: string
  description: string
  icon: Component
  count: number | null
}

const entries = computed<Entry[]>(() => [
  { to: '/orders', label: '我的订单', description: '查看订单与支付状态', icon: List, count: profile.value?.orderCount ?? null },
  { to: '/favorites', label: '我的收藏', description: '收藏的商品都在这里', icon: Star, count: profile.value?.favoriteCount ?? null },
  { to: '/coupons', label: '我的优惠券', description: '领券中心与已领优惠券', icon: Ticket, count: profile.value?.couponCount ?? null },
  { to: '/addresses', label: '收货地址', description: '管理常用收货地址', icon: Location, count: null },
  { to: '/notifications', label: '通知', description: '订单动态与系统通知', icon: Bell, count: null }
])

async function loadProfile(): Promise<void> {
  controller?.abort()
  const current = new AbortController()
  controller = current
  loading.value = true
  loadError.value = false
  try {
    profile.value = await fetchProfile(current.signal)
  } catch (error) {
    if (isRequestCanceled(error)) return
    loadError.value = true
  } finally {
    if (controller === current) loading.value = false
  }
}

async function logout(): Promise<void> {
  try {
    await ElMessageBox.confirm('确定要退出登录吗？', '退出登录', {
      confirmButtonText: '退出登录',
      cancelButtonText: '取消',
      type: 'warning',
      closeOnClickModal: false
    })
  } catch {
    return
  }
  clearLogin()
  ElMessage.success('已退出登录')
  void router.push('/')
}

onMounted(() => { void loadProfile() })
onBeforeUnmount(() => controller?.abort())
</script>

<template>
  <div>
    <h1 class="page-title">个人中心</h1>

    <div v-if="loading && !profile" aria-busy="true" aria-hidden="true">
      <el-card shadow="never" class="user-card">
        <el-skeleton :rows="2" animated />
      </el-card>
    </div>

    <ErrorState v-else-if="loadError && !profile" @retry="loadProfile" />

    <template v-else>
      <el-card shadow="never" class="user-card">
        <div class="user-info">
          <span class="avatar" aria-hidden="true">{{ avatarLetter }}</span>
          <div class="user-body">
            <h2 class="user-name">{{ displayName }}</h2>
            <p class="user-meta">
              <span v-if="profile?.username || session.user?.username">
                用户名 {{ profile?.username || session.user?.username }}
              </span>
              <el-tag size="small" type="info">{{ roleLabel }}</el-tag>
            </p>
            <p v-if="profile?.createTime" class="user-meta">
              注册时间 {{ formatTime(profile.createTime) }}
            </p>
          </div>
        </div>
      </el-card>

      <nav class="entry-grid" aria-label="个人中心入口">
        <EntryCard
          v-for="entry in entries"
          :key="entry.to"
          :to="entry.to"
          :label="entry.label"
          :description="entry.description"
          :icon="entry.icon"
          :count="entry.count"
        />
      </nav>

      <el-button class="logout-btn" :icon="SwitchButton" @click="logout">退出登录</el-button>
    </template>
  </div>
</template>

<style scoped lang="scss" src="./styles/index.scss"></style>
