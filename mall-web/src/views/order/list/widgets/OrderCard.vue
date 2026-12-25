<script setup lang="ts">
import { computed, ref } from 'vue'
import OrderTimeline from './OrderTimeline.vue'
import RefundDialog from './RefundDialog.vue'
import { formatPrice, formatTime, orderStatus } from '@/utils/format'
import type { Order } from '@/types'

const props = defineProps<{ order: Order; acting: 'pay' | 'cancel' | null }>()
defineEmits<{ pay: [order: Order]; cancel: [order: Order]; refunded: [] }>()

const refundVisible = ref(false)
const status = computed(() => orderStatus(props.order.status))
const itemName = (name: string | null | undefined, id: number): string =>
  name || `商品 ${id}`
const hasReceiver = computed<boolean>(
  () =>
    Boolean(props.order.receiverName) ||
    Boolean(props.order.receiverPhone) ||
    Boolean(props.order.receiverAddress)
)

// 优惠信息：discountAmount 有值且 >0 才展示；原价优先 originalAmount，缺失时用 实付+优惠 推算
const discountAmount = computed<number>(() => {
  const value = props.order.discountAmount
  return typeof value === 'number' && value > 0 ? value : 0
})
const originalAmount = computed<number>(() => {
  const value = props.order.originalAmount
  return typeof value === 'number' && value > 0
    ? value
    : props.order.totalAmount + discountAmount.value
})

// 仅已支付/已发货可申请退款；退款中/已退款/待支付/已取消都不显示退款按钮
const canRefund = computed<boolean>(
  () => props.order.status === 'PAID' || props.order.status === 'SHIPPED'
)
</script>

<template>
  <el-card shadow="never" class="order-card">
    <div class="order-head">
      <span class="order-no">订单号：{{ order.orderNo }}</span>
      <span class="order-time">{{ formatTime(order.createTime) }}</span>
      <!-- 状态：语义色 + 文字标签，不只靠颜色（含退款中/已退款） -->
      <el-tag :type="status.type">
        <span class="visually-hidden">订单状态：</span>{{ status.label }}
      </el-tag>
    </div>

    <ul class="order-items">
      <li v-for="item in order.items || []" :key="item.productId" class="order-item">
        <span
          class="item-name"
          :title="itemName(item.productName || item.name, item.productId)"
        >
          {{ itemName(item.productName || item.name, item.productId) }}
        </span>
        <span class="item-count">{{ formatPrice(item.price) }} × {{ item.count }}</span>
        <span class="item-subtotal">
          <span class="visually-hidden">小计</span>{{ formatPrice(item.price * item.count) }}
        </span>
      </li>
    </ul>

    <p v-if="hasReceiver" class="receiver">
      <span class="receiver-label">收货</span>
      <span class="receiver-text">
        {{ order.receiverName || '' }}
        <template v-if="order.receiverPhone">{{ order.receiverPhone }}</template>
        <template v-if="order.receiverAddress">{{ order.receiverAddress }}</template>
      </span>
    </p>

    <div class="order-foot">
      <span class="summary-total">
        <template v-if="discountAmount > 0">
          <span class="original-price">
            <span class="visually-hidden">原价</span>{{ formatPrice(originalAmount) }}
          </span>
          <span class="discount">优惠 -{{ formatPrice(discountAmount) }}</span>
          实付：<span class="total">{{ formatPrice(order.totalAmount) }}</span>
        </template>
        <template v-else>
          总价：<span class="total">{{ formatPrice(order.totalAmount) }}</span>
        </template>
      </span>
      <div v-if="order.status === 'UNPAID'" class="actions">
        <el-button
          :loading="acting === 'cancel'"
          :disabled="acting !== null"
          :aria-label="`取消订单 ${order.orderNo}`"
          @click="$emit('cancel', order)"
        >
          {{ acting === 'cancel' ? '取消中…' : '取消订单' }}
        </el-button>
        <el-button
          type="primary"
          :loading="acting === 'pay'"
          :disabled="acting !== null"
          :aria-label="`支付订单 ${order.orderNo}，金额 ${formatPrice(order.totalAmount)}`"
          @click="$emit('pay', order)"
        >
          {{ acting === 'pay' ? '支付中…' : '模拟支付' }}
        </el-button>
      </div>
      <div v-else-if="canRefund" class="actions">
        <el-button
          :disabled="acting !== null"
          :aria-label="`为订单 ${order.orderNo} 申请退款`"
          @click="refundVisible = true"
        >
          申请退款
        </el-button>
      </div>
    </div>

    <OrderTimeline :order-id="order.id" :order-no="order.orderNo" :status="order.status" />

    <RefundDialog
      v-model="refundVisible"
      :order="order"
      @success="$emit('refunded')"
    />
  </el-card>
</template>

<style scoped lang="scss" src="../styles/OrderCard.scss"></style>
