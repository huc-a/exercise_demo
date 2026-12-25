<template>
  <div class="layout">
    <a class="skip-link" href="#main-content">跳到主内容</a>
    <!-- 移动端抽屉遮罩 -->
    <div
      v-if="isMobile && mobileOpen"
      class="layout__overlay"
      aria-hidden="true"
      @click="mobileOpen = false"
    />

    <!-- 侧边栏：桌面可折叠为图标栏，移动端抽屉式 -->
    <aside
      id="admin-sidebar"
      class="layout__sidebar"
      aria-label="后台导航"
      :inert="isMobile && !mobileOpen"
      :class="{
        'is-collapsed': !isMobile && collapsed,
        'is-mobile-open': isMobile && mobileOpen
      }"
    >
      <div class="layout__logo">
        <span v-if="isMobile || !collapsed">菜牙商城后台</span>
        <span v-else>菜牙</span>
      </div>
      <el-menu
        aria-label="功能菜单"
        :default-active="route.path"
        :collapse="!isMobile && collapsed"
        :collapse-transition="false"
        router
        class="layout__menu"
        @select="mobileOpen = false"
      >
        <el-menu-item v-for="item in menuItems" :key="item.path" :index="item.path">
          <el-icon><component :is="item.icon" /></el-icon>
          <template #title>{{ item.title }}</template>
        </el-menu-item>
      </el-menu>
    </aside>

    <div class="layout__body">
      <!-- 顶栏：折叠按钮 + 标题 + 主题切换 + 用户下拉 -->
      <header class="layout__header">
        <div class="layout__header-left">
          <el-button
            class="layout__collapse-btn"
            text
            :icon="sidebarExpanded ? Fold : Expand"
            :aria-label="sidebarExpanded ? '收起侧边栏' : '展开侧边栏'"
            :aria-expanded="sidebarExpanded"
            aria-controls="admin-sidebar"
            @click="toggleSidebar"
          />
          <h1 class="layout__title">{{ route.meta.title || '菜牙商城后台' }}</h1>
        </div>
        <div class="layout__header-right">
          <ThemeToggle />
          <el-dropdown trigger="click" @command="handleCommand">
            <button type="button" class="layout__user" aria-haspopup="menu" aria-label="用户菜单">
              <el-icon class="layout__avatar"><Avatar /></el-icon>
              <span class="layout__username">{{ displayName }}</span>
              <el-icon><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="password" :icon="Lock">修改密码</el-dropdown-item>
                <el-dropdown-item command="logout" :icon="SwitchButton" divided>
                  退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main id="main-content" class="layout__main" tabindex="-1">
        <router-view />
      </main>
    </div>

    <ChangePasswordDialog ref="passwordDialogRef" />
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import type { Component } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowDown,
  Avatar,
  DataBoard,
  Expand,
  Fold,
  Folder,
  Goods,
  List,
  Lock,
  Star,
  Ticket,
  User,
  SwitchButton
} from '@element-plus/icons-vue'
import ThemeToggle from '@/components/ThemeToggle.vue'
import ChangePasswordDialog from '@/components/ChangePasswordDialog.vue'
import { clearAuth, displayName } from '@/stores/auth'

interface MenuItem {
  path: string
  title: string
  icon: Component
}

const menuItems: MenuItem[] = [
  { path: '/dashboard', title: '数据概览', icon: DataBoard },
  { path: '/products', title: '商品管理', icon: Goods },
  { path: '/categories', title: '分类管理', icon: Folder },
  { path: '/orders', title: '订单管理', icon: List },
  { path: '/users', title: '用户管理', icon: User },
  { path: '/coupons', title: '优惠券管理', icon: Ticket },
  { path: '/reviews', title: '评价管理', icon: Star }
]

const route = useRoute()
const router = useRouter()
const passwordDialogRef = ref<InstanceType<typeof ChangePasswordDialog>>()

/* 响应式侧边栏：桌面折叠 / 移动端（≤768px）默认收起为抽屉 */
const collapsed = ref<boolean>(false)
const mobileOpen = ref<boolean>(false)
const isMobile = ref<boolean>(false)
let mediaQuery: MediaQueryList | undefined

function syncMobile(event: MediaQueryListEvent | MediaQueryList): void {
  isMobile.value = event.matches
  if (!event.matches) mobileOpen.value = false
}

function handleKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape' && isMobile.value) mobileOpen.value = false
}

onMounted(() => {
  mediaQuery = window.matchMedia('(max-width: 768px)')
  syncMobile(mediaQuery)
  mediaQuery.addEventListener('change', syncMobile)
  // 1024px 及以下首屏默认折叠为图标栏，给表格留宽度（之后以手动切换为准）
  if (window.matchMedia('(max-width: 1024px)').matches) collapsed.value = true
  document.addEventListener('keydown', handleKeydown)
})

onBeforeUnmount(() => {
  mediaQuery?.removeEventListener('change', syncMobile)
  document.removeEventListener('keydown', handleKeydown)
})

const sidebarExpanded = computed<boolean>(() =>
  isMobile.value ? mobileOpen.value : !collapsed.value
)

function toggleSidebar(): void {
  if (isMobile.value) mobileOpen.value = !mobileOpen.value
  else collapsed.value = !collapsed.value
}

async function handleCommand(command: string | number | object): Promise<void> {
  if (command === 'password') {
    passwordDialogRef.value?.open()
    return
  }
  if (command !== 'logout') return
  try {
    await ElMessageBox.confirm('确定要退出后台吗？', '提示', {
      type: 'warning',
      confirmButtonText: '退出',
      cancelButtonText: '取消',
      confirmButtonClass: 'el-button--danger'
    })
  } catch {
    return
  }
  clearAuth()
  ElMessage.success('已退出登录')
  await router.push('/login')
}
</script>

<style scoped lang="scss" src="./styles/AdminLayout.scss"></style>
