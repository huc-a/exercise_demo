<template>
  <div class="table-wrap table-wrap--wide" :aria-busy="loading">
    <el-table v-loading="loading" :data="records" border stripe row-key="id">
      <template #empty>
        <el-empty :description="emptyText" :image-size="80" />
      </template>
      <el-table-column type="expand" width="48">
        <template #default="{ row }: { row: Order }">
          <OrderDetailTable :order="row" />
        </template>
      </el-table-column>
      <el-table-column label="订单号" min-width="200">
        <template #default="{ row }: { row: Order }">
          <span class="num ellipsis order-table__no" :title="row.orderNo">{{ row.orderNo }}</span>
        </template>
      </el-table-column>
      <el-table-column label="用户ID" width="90" align="center">
        <template #default="{ row }: { row: Order }">
          <span class="num">{{ row.userId }}</span>
        </template>
      </el-table-column>
      <el-table-column label="收货人" min-width="170">
        <template #default="{ row }: { row: Order }">
          <div class="ellipsis" :title="row.receiverName">{{ row.receiverName }}</div>
          <div class="text-secondary num">{{ row.receiverPhone }}</div>
        </template>
      </el-table-column>
      <el-table-column label="金额" width="120" align="right" header-align="right">
        <template #default="{ row }: { row: Order }">
          <span class="num">¥{{ formatMoney(row.totalAmount) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="优惠金额" width="110" align="right" header-align="right">
        <template #default="{ row }: { row: Order }">
          <span v-if="row.discountAmount && row.discountAmount > 0" class="num order-table__discount">
            -¥{{ formatMoney(row.discountAmount) }}
          </span>
          <span v-else class="text-secondary">—</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="130" align="center">
        <template #default="{ row }: { row: Order }">
          <el-tag :type="ORDER_STATUS_MAP[row.status]?.type ?? 'info'">
            {{ ORDER_STATUS_MAP[row.status]?.text ?? row.status }}
          </el-tag>
          <div
            v-if="row.refundReason"
            class="text-secondary ellipsis order-table__refund-reason"
            :title="row.refundReason"
          >
            {{ row.refundReason }}
          </div>
        </template>
      </el-table-column>
      <el-table-column label="下单时间" width="180">
        <template #default="{ row }: { row: Order }">
          <span class="num">{{ formatTime(row.createTime) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="190" align="center" fixed="right">
        <template #default="{ row }: { row: Order }">
          <el-button
            v-if="row.status === 'PAID'"
            type="primary"
            size="small"
            :loading="shippingId === row.id"
            :disabled="shippingId !== null && shippingId !== row.id"
            :aria-label="`为订单 ${row.orderNo} 发货`"
            @click="emit('ship', row)"
          >
            发货
          </el-button>
          <template v-else-if="row.status === 'REFUNDING'">
            <el-button
              type="success"
              size="small"
              :loading="refundingId === row.id"
              :disabled="refundingId !== null && refundingId !== row.id"
              :aria-label="`同意订单 ${row.orderNo} 的退款`"
              @click="emit('refundApprove', row)"
            >
              同意退款
            </el-button>
            <el-button
              type="danger"
              size="small"
              plain
              :disabled="refundingId !== null"
              :aria-label="`拒绝订单 ${row.orderNo} 的退款`"
              @click="emit('refundReject', row)"
            >
              拒绝
            </el-button>
          </template>
          <span v-else class="text-secondary" aria-label="无可用操作">—</span>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup lang="ts">
import OrderDetailTable from './OrderDetailTable.vue'
import { ORDER_STATUS_MAP } from '../constants'
import { formatMoney, formatTime } from '@/utils/format'
import type { Order } from '@/types'

defineProps<{
  records: Order[]
  loading: boolean
  shippingId: number | null
  refundingId: number | null
  emptyText: string
}>()

const emit = defineEmits<{
  ship: [row: Order]
  refundApprove: [row: Order]
  refundReject: [row: Order]
}>()
</script>

<style scoped lang="scss" src="../styles/OrderTable.scss"></style>
