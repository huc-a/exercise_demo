import { createApp } from 'vue'
/**
 * Element Plus 全量引入（保留现状）：按需引入需新增 unplugin-vue-components /
 * unplugin-auto-import 依赖，且 ElMessage/ElMessageBox/v-loading 指令/中文 locale/
 * 深色 css-vars 都要逐项补注册，漏一项即运行时故障，风险大于收益；
 * 页面代码已由路由懒加载分包，EP 主包在 vite.config 中单独拆 vendor 长缓存。
 */
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
// Element Plus 深色变量（html.dark 时生效），须在自有 tokens 之前引入
import 'element-plus/theme-chalk/dark/css-vars.css'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import App from './App.vue'
import router from './router'
import { initTheme } from './composables/useTheme'
import './styles/tokens.scss'
import './styles/base.scss'

// 挂载前初始化主题（index.html 内联脚本已防闪烁，这里同步响应式状态）
initTheme()

const app = createApp(App)
app.use(ElementPlus, { locale: zhCn })
app.use(router)
app.mount('#app')
