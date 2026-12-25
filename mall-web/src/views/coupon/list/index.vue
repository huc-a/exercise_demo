<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import ErrorState from '@/components/ErrorState.vue'
import CouponCard from './widgets/CouponCard.vue'
import { claimCoupon, fetchCoupons, fetchMyCoupons } from './services'
import { isRequestCanceled } from '@/services/http'
import type { Coupon, UserCoupon } from '@/types'

type CardState = 'claimable' | 'claimed' | 'unused' | 'used' | 'expired' | 'unknown'

const activeTab = ref<string>('center')
const coupons = ref<Coupon[]>([])
const myCoupons = ref<UserCoupon[]>([])
const statusFilter = ref('')
const loadingCenter = ref(false)
const loadingMine = ref(false)
const errorCenter = ref(false)
const errorMine = ref(false)
const claimingId = ref<number | null>(null)
let centerController: AbortController | null = null
let mineController: AbortController | null = null

async function loadCenter(): Promise<void> {
  centerController?.abort()
  const current = new AbortController()
  centerController = current
  loadingCenter.value = true
  errorCenter.value = false
  try {
    coupons.value = await fetchCoupons(current.signal)
  } catch (error) {
    if (isRequestCanceled(error)) return
    coupons.value = []
    errorCenter.value = true
  } finally {
    if (centerController === current) loadingCenter.value = false
  }
}

async function loadMine(): Promise<void> {
  mineController?.abort()
  const current = new AbortController()
  mineController = current
  loadingMine.value = true
  errorMine.value = false
  try {
    myCoupons.value = await fetchMyCoupons(statusFilter.value, current.signal)
  } catch (error) {
    if (isRequestCanceled(error)) return
    myCoupons.value = []
    errorMine.value = true
  } finally {
    if (mineController === current) loadingMine.value = false
  }
}

function refreshAll(): void {
  void loadCenter()
  void loadMine()
}

async function handleClaim(coupon: Coupon): Promise<void> {
  if (claimingId.value !== null || coupon.claimed) return
  claimingId.value = coupon.id
  try {
    await claimCoupon(coupon.id)
    ElMessage.success('领取成功，可在「我的优惠券」中查看')
    refreshAll()
  } catch {
    // 错误已由拦截器提示（如已领完/已领取）
  } finally {
    claimingId.value = null
  }
}

function myState(coupon: UserCoupon): CardState {
  if (coupon.status === 'UNUSED') return 'unused'
  if (coupon.status === 'USED') return 'used'
  if (coupon.status === 'EXPIRED') return 'expired'
  return 'unknown'
}

onMounted(refreshAll)
onBeforeUnmount(() => {
  centerController?.abort()
  mineController?.abort()
})
</script>

<template>
  <div>
    <div class="page-head">
      <h1 class="page-title">优惠券中心</h1>
      <el-button
        text
        :icon="Refresh"
        :loading="loadingCenter || loadingMine"
        :disabled="loadingCenter || loadingMine"
        @click="refreshAll"
      >
        刷新
      </el-button>
    </div>

    <el-tabs v-model="activeTab">
      <el-tab-pane label="领券中心" name="center">
        <div v-if="loadingCenter && coupons.length === 0" class="grid" aria-busy="true" aria-hidden="true">
          <el-card v-for="n in 4" :key="n" shadow="never">
            <el-skeleton :rows="2" animated />
          </el-card>
        </div>
        <ErrorState v-else-if="errorCenter" @retry="loadCenter" />
        <div v-else v-loading="loadingCenter" :aria-busy="loadingCenter">
          <el-empty v-if="!loadingCenter && coupons.length === 0" description="暂无可领取的优惠券" />
          <div v-else class="grid">
            <CouponCard
              v-for="coupon in coupons"
              :key="coupon.id"
              :name="coupon.name"
              :amount="coupon.amount"
              :threshold="coupon.threshold"
              :expire-time="coupon.expireTime"
              :description="coupon.description"
              :state="coupon.claimed ? 'claimed' : 'claimable'"
              :claiming="claimingId === coupon.id"
              @claim="handleClaim(coupon)"
            />
          </div>
        </div>
      </el-tab-pane>

      <el-tab-pane label="我的优惠券" name="mine">
        <el-radio-group
          v-model="statusFilter"
          class="status-filter"
          aria-label="按状态筛选我的优惠券"
          @change="loadMine"
        >
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button value="UNUSED">未使用</el-radio-button>
          <el-radio-button value="USED">已使用</el-radio-button>
          <el-radio-button value="EXPIRED">已过期</el-radio-button>
        </el-radio-group>

        <div v-if="loadingMine && myCoupons.length === 0" class="grid" aria-busy="true" aria-hidden="true">
          <el-card v-for="n in 4" :key="n" shadow="never">
            <el-skeleton :rows="2" animated />
          </el-card>
        </div>
        <ErrorState v-else-if="errorMine" @retry="loadMine" />
        <div v-else v-loading="loadingMine" :aria-busy="loadingMine">
          <el-empty v-if="!loadingMine && myCoupons.length === 0" description="暂无优惠券">
            <el-button type="primary" @click="activeTab = 'center'">去领券中心看看</el-button>
          </el-empty>
          <div v-else class="grid">
            <CouponCard
              v-for="coupon in myCoupons"
              :key="coupon.id"
              :name="coupon.name"
              :amount="coupon.amount"
              :threshold="coupon.threshold"
              :expire-time="coupon.expireTime"
              :state="myState(coupon)"
              :status-label="coupon.status"
            />
          </div>
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<style scoped lang="scss" src="./styles/index.scss"></style>
