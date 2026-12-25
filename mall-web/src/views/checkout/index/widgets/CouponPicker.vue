<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { formatPrice, formatTime } from '@/utils/format'
import type { UserCoupon } from '@/types'

const props = defineProps<{
  coupons: UserCoupon[]
  /** 商品总额：判断门槛是否满足 */
  total: number
  loading: boolean
  loadError: boolean
  modelValue: number | null
}>()
const emit = defineEmits<{ 'update:modelValue': [id: number | null]; retry: [] }>()

const router = useRouter()

const selectedId = computed<number | null>({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

function isExpired(coupon: UserCoupon): boolean {
  if (!coupon.expireTime) return false
  const time = new Date(coupon.expireTime).getTime()
  return !Number.isNaN(time) && time < Date.now()
}

/** 不可用原因；可用返回空串 */
function disabledReason(coupon: UserCoupon): string {
  if (isExpired(coupon)) return '已过期'
  if (coupon.threshold > props.total) {
    return `还差 ${formatPrice(coupon.threshold - props.total)} 可用`
  }
  return ''
}

// 可用的排前面（面额大的优先），不可用的置灰排后面
const sortedCoupons = computed<UserCoupon[]>(() =>
  [...props.coupons].sort((a, b) => {
    const usableA = disabledReason(a) === '' ? 0 : 1
    const usableB = disabledReason(b) === '' ? 0 : 1
    return usableA - usableB || b.amount - a.amount
  })
)
</script>

<template>
  <el-card shadow="never" class="card">
    <h2 class="section-title">优惠券</h2>

    <el-skeleton v-if="loading" :rows="2" animated />

    <!-- 加载失败不阻塞下单：提示后可不用券直接提交 -->
    <el-alert
      v-else-if="loadError"
      type="warning"
      :closable="false"
      show-icon
      title="优惠券加载失败，可不用券直接下单，或重试加载"
    >
      <el-button size="small" class="alert-action" @click="$emit('retry')">重新加载</el-button>
    </el-alert>

    <div v-else-if="coupons.length === 0" class="empty-tip">
      <span>暂无可用优惠券</span>
      <el-button text type="primary" size="small" @click="router.push('/coupons')">
        去领券中心看看
      </el-button>
    </div>

    <div v-else class="coupon-list" role="radiogroup" aria-label="选择优惠券">
      <label class="coupon-card" :class="{ selected: selectedId === null }">
        <input
          v-model="selectedId"
          type="radio"
          class="visually-hidden"
          name="checkout-coupon"
          :value="null"
        />
        <span class="coupon-none">不使用优惠券</span>
      </label>

      <label
        v-for="coupon in sortedCoupons"
        :key="coupon.id"
        class="coupon-card"
        :class="{
          selected: selectedId === coupon.id,
          disabled: disabledReason(coupon) !== ''
        }"
      >
        <input
          v-model="selectedId"
          type="radio"
          class="visually-hidden"
          name="checkout-coupon"
          :value="coupon.id"
          :disabled="disabledReason(coupon) !== ''"
        />
        <span class="coupon-amount">{{ formatPrice(coupon.amount) }}</span>
        <span class="coupon-meta">
          <span class="coupon-name">{{ coupon.name }}</span>
          <span class="coupon-rule">
            {{ coupon.threshold > 0 ? `满 ${formatPrice(coupon.threshold)} 可用` : '无门槛' }}
            <template v-if="coupon.expireTime">
              · {{ formatTime(coupon.expireTime) }} 到期
            </template>
          </span>
        </span>
        <span v-if="disabledReason(coupon)" class="coupon-reason">
          {{ disabledReason(coupon) }}
        </span>
        <el-tag v-else-if="selectedId === coupon.id" size="small" type="success">已选</el-tag>
      </label>
    </div>
  </el-card>
</template>

<style scoped lang="scss" src="../styles/CouponPicker.scss"></style>
