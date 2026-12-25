import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import 'element-plus/theme-chalk/dark/css-vars.css'
import '@/styles/base.scss'
import App from './App.vue'
import router from './router'
import { initTheme } from '@/composables/useTheme'
import { setUnauthorizedHandler } from '@/services/http'

// 挂载前初始化主题，防闪烁（index.html 内联脚本已先行设置 dark 类）
initTheme()

// 401 统一跳登录页并带回跳地址（站内路径，登录页再做安全校验）
setUnauthorizedHandler(() => {
  const current = router.currentRoute.value.fullPath
  void router.push({ path: '/login', query: { redirect: current } })
})

createApp(App).use(router).use(ElementPlus).mount('#app')
