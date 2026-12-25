<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import ErrorState from '@/components/ErrorState.vue'
import OrderCard from './widgets/OrderCard.vue'
import { cancelOrder, fetchOrders, payOrder } from './services'
import { isRequestCanceled } from '@/services/http'
import { formatPrice } from '@/utils/format'
import type { Order } from '@/types'

const router = useRouter()
const orders = ref<Order[]>([])
const loading = ref(false)
const loadError = ref(false)
// 正在操作的订单与动作：只让被点的按钮转圈，两个按钮都禁用防重复点击
const actingId = ref<number | null>(null)
const actingAction = ref<'pay' | 'cancel' | null>(null)
let controller: AbortController | null = null

async function loadOrders(): Promise<void> {
  controller?.abort()
  const current = new AbortController()
  controller = current
  loading.value = true
  loadError.value = false
  try {
    orders.value = (await fetchOrders(current.signal)) ?? []
  } catch (error) {
    if (isRequestCanceled(error)) return
    orders.value = []
    loadError.value = true
  } finally {
    if (controller === current) loading.value = false
  }
}

/** 模拟支付：先确认金额，再请求；结果 toast + 列表刷新 */
async function pay(order: Order): Promise<void> {
  if (actingId.value !== null) return
  try {
    await ElMessageBox.confirm(
      `确认支付订单 ${order.orderNo}，金额 ${formatPrice(order.totalAmount)}？`,
      '模拟支付',
      {
        confirmButtonText: '确认支付',
        cancelButtonText: '取消',
        type: 'info',
        closeOnClickModal: false
      }
    )
  } catch {
    return
  }
  actingId.value = order.id
  actingAction.value = 'pay'
  try {
    await payOrder(order.id)
    ElMessage.success('支付成功')
    await loadOrders()
  } catch {
    // 错误已由拦截器提示
  } finally {
    actingId.value = null
    actingAction.value = null
  }
}

/** 取消订单（危险操作二次确认；Esc/取消按钮关闭，点击遮罩不关闭） */
async function cancel(order: Order): Promise<void> {
  if (actingId.value !== null) return
  try {
    await ElMessageBox.confirm('确定要取消这笔订单吗？', '提示', {
      confirmButtonText: '确定取消',
      cancelButtonText: '再想想',
      type: 'warning',
      closeOnClickModal: false
    })
  } catch {
    return
  }
  actingId.value = order.id
  actingAction.value = 'cancel'
  try {
    await cancelOrder(order.id)
    ElMessage.success('订单已取消')
    await loadOrders()
  } catch {
    // 错误已由拦截器提示
  } finally {
    actingId.value = null
    actingAction.value = null
  }
}

onMounted(() => { void loadOrders() })
onBeforeUnmount(() => controller?.abort())
</script>

<template>
  <div>
    <div class="page-head">
      <h1 class="page-title">我的订单</h1>
      <el-button
        text
        :icon="Refresh"
        :loading="loading"
        :disabled="loading"
        @click="loadOrders"
      >
        刷新
      </el-button>
    </div>

    <div v-if="loading && orders.length === 0" aria-busy="true" aria-hidden="true">
      <el-card v-for="n in 3" :key="n" shadow="never" class="skeleton-card">
        <el-skeleton :rows="3" animated />
      </el-card>
    </div>

    <ErrorState v-else-if="loadError" @retry="loadOrders" />

    <div v-else v-loading="loading" :aria-busy="loading">
      <el-empty v-if="!loading && orders.length === 0" description="还没有订单">
        <el-button type="primary" @click="router.push('/')">去逛逛</el-button>
      </el-empty>
      <OrderCard
        v-for="order in orders"
        :key="order.id"
        :order="order"
        :acting="actingId === order.id ? actingAction : null"
        @pay="pay"
        @cancel="cancel"
        @refunded="loadOrders"
      />
    </div>
  </div>
</template>

<style scoped lang="scss" src="./styles/index.scss"></style>
