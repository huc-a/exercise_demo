<script setup lang="ts">
import { computed } from 'vue'
import { formatPrice, formatTime } from '@/utils/format'

// 优惠券卡：领券中心与我的优惠券共用，state 决定徽标与按钮
type CouponCardState = 'claimable' | 'claimed' | 'unused' | 'used' | 'expired' | 'unknown'

const props = withDefaults(
  defineProps<{
    name: string
    amount: number
    threshold: number
    expireTime: string | null
    description?: string | null
    state: CouponCardState
    statusLabel?: string
    claiming?: boolean
  }>(),
  { description: null, statusLabel: '', claiming: false }
)
defineEmits<{ claim: [] }>()

const amountText = computed<string>(() => {
  const text = formatPrice(props.amount)
  return text.endsWith('.00') ? text.slice(0, -3) : text
})
const thresholdText = computed<string>(() =>
  props.threshold > 0 ? `满 ${formatPrice(props.threshold)} 可用` : '无门槛'
)
const expireText = computed<string>(() =>
  props.expireTime ? `有效期至 ${formatTime(props.expireTime)}` : '长期有效'
)
const badge = computed<{ label: string; type: 'success' | 'info' | 'warning' } | null>(() => {
  if (props.state === 'claimed') return { label: '已领取', type: 'info' }
  if (props.state === 'unused') return { label: '未使用', type: 'success' }
  if (props.state === 'used') return { label: '已使用', type: 'info' }
  if (props.state === 'expired') return { label: '已过期', type: 'warning' }
  if (props.state === 'unknown' && props.statusLabel) {
    return { label: props.statusLabel, type: 'info' }
  }
  return null
})
const muted = computed<boolean>(() => props.state === 'used' || props.state === 'expired')
</script>

<template>
  <article class="coupon-card" :class="{ 'is-muted': muted }">
    <div class="coupon-amount">
      <span class="amount">{{ amountText }}</span>
      <span class="threshold">{{ thresholdText }}</span>
    </div>
    <div class="coupon-body">
      <h2 class="coupon-name">{{ name }}</h2>
      <p v-if="description" class="coupon-desc">{{ description }}</p>
      <p class="coupon-expire">{{ expireText }}</p>
    </div>
    <div class="coupon-side">
      <el-tag v-if="badge" size="small" :type="badge.type">{{ badge.label }}</el-tag>
      <el-button
        v-if="state === 'claimable'"
        type="primary"
        size="small"
        :loading="claiming"
        :disabled="claiming"
        :aria-label="`领取优惠券：${name}`"
        @click="$emit('claim')"
      >
        立即领取
      </el-button>
      <el-button v-else-if="state === 'claimed'" size="small" disabled>已领取</el-button>
    </div>
  </article>
</template>

<style scoped lang="scss" src="../styles/CouponCard.scss"></style>
