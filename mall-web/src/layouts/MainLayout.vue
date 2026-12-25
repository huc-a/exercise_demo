<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Bell, Close, House, Menu, ShoppingCart, Tickets, User } from '@element-plus/icons-vue'
import ThemeToggle from '@/components/ThemeToggle.vue'
import { cartCount } from '@/stores/cart'
import { clearLogin, isLoggedIn, session, setLogin } from '@/stores/session'
import { fetchCurrentUser } from '@/services/auth'

const route = useRoute()
const router = useRouter()
const menuOpen = ref(false)
const menuButtonRef = ref<HTMLButtonElement | null>(null)

// 路由切换时收起移动端菜单
watch(() => route.fullPath, () => { menuOpen.value = false })

// Esc 关闭移动端菜单并把焦点还给菜单按钮（弹窗类交互的焦点管理）
function onHeaderKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape' && menuOpen.value) {
    menuOpen.value = false
    menuButtonRef.value?.focus()
  }
}

// 有 token 但本地用户信息缺失时，用 /api/users/me 补齐；
// token 失效会由 http 拦截器清登录态并跳登录。用户信息齐全时不额外请求，
// 避免公共页面因校验请求失败被打扰，失效会在访问受保护接口时统一处理。
onMounted(async () => {
  const token = session.token
  if (!token || session.user) return
  try {
    const user = await fetchCurrentUser()
    if (session.token === token) setLogin(token, user)
  } catch {
    // 拦截器已处理提示/跳转，这里不重复处理
  }
})

function logout(): void {
  clearLogin()
  ElMessage.success('已退出登录')
  void router.push('/')
}
</script>

<template>
  <div class="layout">
    <a class="skip-link" href="#main-content">跳到主要内容</a>
    <header class="header" @keydown="onHeaderKeydown">
      <div class="header-inner">
        <router-link to="/" class="logo" aria-label="菜牙商城首页">菜牙商城</router-link>

        <button
          ref="menuButtonRef"
          type="button"
          class="menu-button"
          aria-controls="main-nav"
          :aria-expanded="menuOpen"
          :aria-label="menuOpen ? '关闭导航菜单' : '打开导航菜单'"
          @click="menuOpen = !menuOpen"
        >
          <el-icon :size="20" aria-hidden="true">
            <Close v-if="menuOpen" /><Menu v-else />
          </el-icon>
        </button>

        <nav
          id="main-nav"
          class="nav"
          :class="{ 'nav--open': menuOpen }"
          aria-label="主导航"
        >
          <router-link to="/" class="nav-item">
            <el-icon aria-hidden="true"><House /></el-icon> 首页
          </router-link>
          <router-link
            to="/cart"
            class="nav-item"
            :aria-label="cartCount > 0 ? `购物车，共 ${cartCount} 件商品` : '购物车'"
          >
            <el-badge :value="cartCount" :hidden="cartCount === 0" aria-hidden="true">
              <span class="nav-item-inner">
                <el-icon aria-hidden="true"><ShoppingCart /></el-icon> 购物车
              </span>
            </el-badge>
          </router-link>
          <router-link to="/orders" class="nav-item">
            <el-icon aria-hidden="true"><Tickets /></el-icon> 我的订单
          </router-link>
          <router-link to="/notifications" class="nav-item">
            <el-icon aria-hidden="true"><Bell /></el-icon> 通知
          </router-link>
          <router-link to="/profile" class="nav-item">
            <el-icon aria-hidden="true"><User /></el-icon> 个人中心
          </router-link>
        </nav>

        <div class="user-area">
          <ThemeToggle />
          <template v-if="isLoggedIn">
            <router-link
              to="/profile"
              class="nickname"
              :title="session.user?.nickname || session.user?.username"
            >
              {{ session.user?.nickname || session.user?.username }}
            </router-link>
            <el-button size="small" @click="logout">退出</el-button>
          </template>
          <template v-else>
            <el-button size="small" @click="router.push('/login')">登录</el-button>
            <el-button size="small" type="primary" @click="router.push('/register')">注册</el-button>
          </template>
        </div>
      </div>
    </header>

    <main id="main-content" class="main" tabindex="-1">
      <router-view />
    </main>

    <footer class="footer">菜牙商城 · 微服务练手项目（Spring Cloud Alibaba + Vue 3）</footer>
  </div>
</template>

<style scoped lang="scss" src="./styles/MainLayout.scss"></style>
