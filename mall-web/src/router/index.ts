import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { session } from '@/stores/session'

declare module 'vue-router' {
  interface RouteMeta {
    title: string
    requiresAuth?: boolean
  }
}

// 集中路由：全部懒加载，meta 含标题与是否需要登录
const routes: RouteRecordRaw[] = [
  {
    path: '/',
    name: 'home',
    component: () => import('@/views/home/index/index.vue'),
    meta: { title: '首页' }
  },
  {
    path: '/product/:id',
    name: 'product',
    component: () => import('@/views/product/detail/index.vue'),
    meta: { title: '商品详情' }
  },
  {
    path: '/cart',
    name: 'cart',
    component: () => import('@/views/cart/index/index.vue'),
    meta: { title: '购物车' }
  },
  {
    path: '/checkout',
    name: 'checkout',
    component: () => import('@/views/checkout/index/index.vue'),
    meta: { title: '确认订单', requiresAuth: true }
  },
  {
    path: '/orders',
    name: 'orders',
    component: () => import('@/views/order/list/index.vue'),
    meta: { title: '我的订单', requiresAuth: true }
  },
  {
    path: '/notifications',
    name: 'notifications',
    component: () => import('@/views/notification/list/index.vue'),
    meta: { title: '通知', requiresAuth: true }
  },
  {
    path: '/profile',
    name: 'profile',
    component: () => import('@/views/profile/index/index.vue'),
    meta: { title: '个人中心', requiresAuth: true }
  },
  {
    path: '/favorites',
    name: 'favorites',
    component: () => import('@/views/favorite/list/index.vue'),
    meta: { title: '我的收藏', requiresAuth: true }
  },
  {
    path: '/addresses',
    name: 'addresses',
    component: () => import('@/views/address/list/index.vue'),
    meta: { title: '收货地址', requiresAuth: true }
  },
  {
    path: '/coupons',
    name: 'coupons',
    component: () => import('@/views/coupon/list/index.vue'),
    meta: { title: '优惠券中心', requiresAuth: true }
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/auth/login/index.vue'),
    meta: { title: '登录' }
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/auth/register/index.vue'),
    meta: { title: '注册' }
  },
  { path: '/:pathMatch(.*)*', redirect: '/', meta: { title: '首页' } }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

// 路由守卫：需要登录的页面，没登录就跳登录页并带上回跳地址
router.beforeEach((to) => {
  if (to.meta.requiresAuth && !session.token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} - 菜牙商城` : '菜牙商城'
})

export default router
