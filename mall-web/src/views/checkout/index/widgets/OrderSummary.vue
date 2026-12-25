<script setup lang="ts">
import { formatPrice } from '@/utils/format'
import type { CartItem } from '@/types'

defineProps<{
  items: CartItem[]
  count: number
  /** 商品总额（优惠前） */
  total: number
  /** 优惠金额（已按实付下限封顶，三行可加总对齐） */
  discount: number
  /** 实付金额 = 商品总额 - 优惠 */
  payable: number
  submitting: boolean
}>()
defineEmits<{ submit: [] }>()
</script>

<template>
  <el-card shadow="never" class="card">
    <h2 class="section-title">商品清单</h2>
    <ul class="order-list">
      <li v-for="item in items" :key="item.productId" class="order-item">
        <span class="item-name" :title="item.name">{{ item.name }}</span>
        <span class="item-count">{{ formatPrice(item.price) }} × {{ item.count }}</span>
        <span class="item-subtotal">
          <span class="visually-hidden">小计</span>{{ formatPrice(item.price * item.count) }}
        </span>
      </li>
    </ul>

    <dl class="amount-rows">
      <div class="amount-row">
        <dt>商品总额（{{ count }} 件）</dt>
        <dd>{{ formatPrice(total) }}</dd>
      </div>
      <div class="amount-row discount-row">
        <dt>优惠券优惠</dt>
        <dd>{{ discount > 0 ? `-${formatPrice(discount)}` : formatPrice(0) }}</dd>
      </div>
      <div class="amount-row payable-row">
        <dt>实付金额</dt>
        <dd class="total">{{ formatPrice(payable) }}</dd>
      </div>
    </dl>

    <div class="summary">
      <el-button
        type="primary"
        size="large"
        class="submit-btn"
        :loading="submitting"
        :disabled="submitting"
        @click="$emit('submit')"
      >
        {{ submitting ? '提交中…' : '提交订单' }}
      </el-button>
    </div>
  </el-card>
</template>

<style scoped lang="scss" src="../styles/OrderSummary.scss"></style>
