<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import CouponPicker from './widgets/CouponPicker.vue'
import OrderSummary from './widgets/OrderSummary.vue'
import ReceiverSection from './widgets/ReceiverSection.vue'
import { createOrder, fetchAddresses, fetchMyCoupons } from './services'
import { cartCount, cartStore, cartTotal, clearCart } from '@/stores/cart'
import type { Address, CreateOrderPayload, UserCoupon } from '@/types'

const router = useRouter()
const receiverRef = ref<InstanceType<typeof ReceiverSection> | null>(null)
const submitting = ref(false)

// 幂等键：每次进入结算页生成一个，失败重试复用同一个（防重复下单），
// 提交成功后失效（重新生成，下一次进入结算页也会重新生成）。
function newIdempotencyKey(): string {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) return crypto.randomUUID()
  return `${Date.now()}-${Math.random().toString(36).slice(2)}-${Math.random().toString(36).slice(2)}`
}
const idempotencyKey = ref(newIdempotencyKey())

// 地址簿：加载失败不阻塞下单，ReceiverSection 自动落到手动填写并可重试
const addresses = ref<Address[]>([])
const addressesLoading = ref(true)
const addressesError = ref(false)

async function loadAddresses(): Promise<void> {
  addressesLoading.value = true
  addressesError.value = false
  try {
    addresses.value = await fetchAddresses()
  } catch {
    addresses.value = []
    addressesError.value = true
  } finally {
    addressesLoading.value = false
  }
}

// 优惠券：加载失败不阻塞下单，提示后可不用券提交
const coupons = ref<UserCoupon[]>([])
const couponsLoading = ref(true)
const couponsError = ref(false)
const selectedCouponId = ref<number | null>(null)

async function loadCoupons(): Promise<void> {
  couponsLoading.value = true
  couponsError.value = false
  try {
    coupons.value = await fetchMyCoupons()
    // 重载后已选券不存在则清掉选择，避免带无效 id 下单
    if (!coupons.value.some((coupon) => coupon.id === selectedCouponId.value)) {
      selectedCouponId.value = null
    }
  } catch {
    coupons.value = []
    couponsError.value = true
    selectedCouponId.value = null
  } finally {
    couponsLoading.value = false
  }
}

/** 当前选中的券（仅当满足门槛且未过期时才算数，否则自动失效不带券下单） */
const selectedCoupon = computed<UserCoupon | null>(() => {
  const coupon = coupons.value.find((item) => item.id === selectedCouponId.value)
  if (!coupon || coupon.threshold > cartTotal.value) return null
  if (coupon.expireTime) {
    const expireAt = new Date(coupon.expireTime).getTime()
    if (!Number.isNaN(expireAt) && expireAt < Date.now()) return null
  }
  return coupon
})

function round2(value: number): number {
  return Math.round(value * 100) / 100
}

// 实付下限 0.01：券面额可能 ≥ 商品总额，避免 0 元单被后端/支付拒绝；
// 展示的优惠金额按此封顶，保证 总额 - 优惠 = 实付 三行对齐。最终金额以后端核算为准。
const payable = computed<number>(() => {
  const discount = selectedCoupon.value?.amount ?? 0
  return round2(Math.max(cartTotal.value - discount, cartTotal.value > 0 ? 0.01 : 0))
})
const discount = computed<number>(() => round2(cartTotal.value - payable.value))

// 购物车为空时不该进结算页，送回购物车；否则并行加载地址簿与优惠券
onMounted(() => {
  if (cartStore.items.length === 0) {
    void router.replace('/cart')
    return
  }
  void loadAddresses()
  void loadCoupons()
})

async function submitOrder(): Promise<void> {
  if (submitting.value) return
  const receiver = await receiverRef.value?.getReceiver()
  if (!receiver) return
  submitting.value = true
  try {
    const payload: CreateOrderPayload = {
      items: cartStore.items.map((item) => ({ productId: item.productId, count: item.count })),
      receiverName: receiver.receiverName,
      receiverPhone: receiver.receiverPhone,
      receiverAddress: receiver.receiverAddress
    }
    // 选了可用券才带 userCouponId（我的券 id）
    if (selectedCoupon.value) payload.userCouponId = selectedCoupon.value.id
    await createOrder(payload, idempotencyKey.value)
    idempotencyKey.value = newIdempotencyKey()
    clearCart()
    ElMessage.success({
      message: '下单成功，正在跳转到我的订单',
      duration: 2500
    })
    void router.push('/orders')
  } catch {
    // 错误已由拦截器提示（如库存不足/券不可用），购物车与幂等键保留方便重试
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div>
    <h1 class="page-title">确认订单</h1>

    <div class="checkout-grid">
      <div class="checkout-main">
        <ReceiverSection
          ref="receiverRef"
          :addresses="addresses"
          :loading="addressesLoading"
          :load-error="addressesError"
          @retry="loadAddresses"
          @submit="submitOrder"
        />
        <CouponPicker
          v-model="selectedCouponId"
          :coupons="coupons"
          :total="cartTotal"
          :loading="couponsLoading"
          :load-error="couponsError"
          @retry="loadCoupons"
        />
      </div>

      <OrderSummary
        :items="cartStore.items"
        :count="cartCount"
        :total="cartTotal"
        :discount="discount"
        :payable="payable"
        :submitting="submitting"
        @submit="submitOrder"
      />
    </div>
  </div>
</template>

<style scoped lang="scss" src="./styles/index.scss"></style>
