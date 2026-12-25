<template>
  <el-card shadow="never" class="order-page">
    <div class="page-toolbar">
      <el-radio-group v-model="statusFilter" class="order-page__filter" aria-label="按订单状态筛选" @change="handleFilterChange">
        <el-radio-button
          v-for="option in ORDER_FILTER_OPTIONS"
          :key="option.value || 'ALL'"
          :value="option.value"
        >
          {{ option.label }}
        </el-radio-button>
      </el-radio-group>
      <span class="page-toolbar__spacer" />
      <el-button :icon="Refresh" :loading="loading" @click="loadData">刷新</el-button>
    </div>

    <div v-if="loadError && records.length === 0 && !loading" class="load-error" role="alert">
      <p>订单列表加载失败，请检查网络后重试。</p>
      <el-button type="primary" :icon="Refresh" :loading="loading" @click="loadData">重新加载</el-button>
    </div>
    <OrderTable
      v-else
      :records="records"
      :loading="loading"
      :shipping-id="shippingId"
      :refunding-id="refundingId"
      :empty-text="statusFilter ? '该状态下暂无订单' : '暂无订单'"
      @ship="handleShip"
      @refund-approve="handleRefundApprove"
      @refund-reject="handleRefundReject"
    />

    <nav aria-label="订单列表分页">
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="size"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next, jumper"
        class="page-pagination"
        @current-change="loadData"
        @size-change="handleSizeChange"
      />
    </nav>
  </el-card>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import OrderTable from './widgets/OrderTable.vue'
import { ORDER_FILTER_OPTIONS } from './constants'
import { formatMoney } from '@/utils/format'
import { approveRefund, getOrders, rejectRefund, shipOrder } from './services'
import type { Order, OrderStatus } from '@/types'

const loading = ref<boolean>(false)
const loadError = ref<boolean>(false)
const records = ref<Order[]>([])
const total = ref<number>(0)
const page = ref<number>(1)
const size = ref<number>(10)
const statusFilter = ref<OrderStatus | ''>('')
const shippingId = ref<number | null>(null)
const refundingId = ref<number | null>(null)

let requestSeq = 0

async function loadData(): Promise<void> {
  const seq = ++requestSeq
  loading.value = true
  try {
    const data = await getOrders({
      status: statusFilter.value || undefined,
      page: page.value,
      size: size.value
    })
    if (seq !== requestSeq) return // 旧请求后到不覆盖新结果（防筛选竞态）
    records.value = data.records ?? []
    total.value = data.total ?? 0
    loadError.value = false
  } catch {
    if (seq === requestSeq) loadError.value = true
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

function handleFilterChange(): void {
  page.value = 1
  void loadData()
}

function handleSizeChange(): void {
  page.value = 1
  void loadData()
}

async function handleShip(row: Order): Promise<void> {
  if (shippingId.value !== null) return
  try {
    await ElMessageBox.confirm(
      `确定对订单 ${row.orderNo} 发货吗？收货人：${row.receiverName}，金额 ¥${formatMoney(row.totalAmount)}。`,
      '发货确认',
      {
        type: 'info',
        confirmButtonText: '发货',
        cancelButtonText: '取消'
      }
    )
  } catch {
    return
  }
  shippingId.value = row.id
  try {
    await shipOrder(row.id)
    ElMessage.success('发货成功')
    await loadData()
  } catch {
    // 错误提示已由拦截器弹出
  } finally {
    shippingId.value = null
  }
}

async function handleRefund(row: Order, approve: boolean): Promise<void> {
  if (refundingId.value !== null) return
  const action = approve ? '同意退款' : '拒绝退款'
  try {
    await ElMessageBox.confirm(
      `${action}订单 ${row.orderNo}？金额 ¥${formatMoney(row.totalAmount)}` +
        (row.refundReason ? `，退款原因：${row.refundReason}` : '') +
        '。',
      `${action}确认`,
      {
        type: 'warning',
        confirmButtonText: action,
        cancelButtonText: '取消',
        confirmButtonClass: approve ? undefined : 'el-button--danger'
      }
    )
  } catch {
    return
  }
  refundingId.value = row.id
  try {
    if (approve) await approveRefund(row.id)
    else await rejectRefund(row.id)
    ElMessage.success(approve ? '已同意退款' : '已拒绝退款')
    await loadData()
  } catch {
    // 错误提示已由拦截器弹出
  } finally {
    refundingId.value = null
  }
}

function handleRefundApprove(row: Order): Promise<void> {
  return handleRefund(row, true)
}

function handleRefundReject(row: Order): Promise<void> {
  return handleRefund(row, false)
}

onMounted(loadData)
</script>

<style scoped lang="scss" src="./styles/index.scss"></style>
