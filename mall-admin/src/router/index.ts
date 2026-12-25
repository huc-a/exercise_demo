import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'
import { isAdmin } from '@/stores/auth'

declare module 'vue-router' {
  interface RouteMeta {
    title: string
    /** 需要管理员登录态（后台页默认 true，登录页 false） */
    requiresAdmin?: boolean
  }
}

/** 集中路由：懒加载 + meta 标题/权限 */
const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/auth/login/index.vue'),
    meta: { title: '登录', requiresAdmin: false }
  },
  {
    path: '/',
    component: () => import('@/layouts/AdminLayout.vue'),
    redirect: '/dashboard',
    meta: { title: '菜牙商城后台', requiresAdmin: true },
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/index/index.vue'),
        meta: { title: '数据概览', requiresAdmin: true }
      },
      {
        path: 'products',
        name: 'Products',
        component: () => import('@/views/product/list/index.vue'),
        meta: { title: '商品管理', requiresAdmin: true }
      },
      {
        path: 'categories',
        name: 'Categories',
        component: () => import('@/views/category/list/index.vue'),
        meta: { title: '分类管理', requiresAdmin: true }
      },
      {
        path: 'users',
        name: 'Users',
        component: () => import('@/views/user/list/index.vue'),
        meta: { title: '用户管理', requiresAdmin: true }
      },
      {
        path: 'coupons',
        name: 'Coupons',
        component: () => import('@/views/coupon/list/index.vue'),
        meta: { title: '优惠券管理', requiresAdmin: true }
      },
      {
        path: 'reviews',
        name: 'Reviews',
        component: () => import('@/views/review/list/index.vue'),
        meta: { title: '评价管理', requiresAdmin: true }
      },
      {
        path: 'orders',
        name: 'Orders',
        component: () => import('@/views/order/list/index.vue'),
        meta: { title: '订单管理', requiresAdmin: true }
      }
    ]
  },
  // 未匹配的路径一律回数据概览（未登录时守卫再转登录页）
  { path: '/:pathMatch(.*)*', redirect: '/dashboard', meta: { title: '数据概览' } }
]

const router = createRouter({ history: createWebHistory(), routes })

// 路由守卫：后台页仅 ADMIN 可进；已登录访问登录页则进后台
router.beforeEach((to) => {
  document.title = `${to.meta.title || '后台'} - 菜牙商城后台`
  if (to.path === '/login') return isAdmin.value ? '/dashboard' : true
  if (to.meta.requiresAdmin !== false && !isAdmin.value) return '/login'
  return true
})

export default router
