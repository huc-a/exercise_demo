<template>
  <div class="dashboard" :aria-busy="loading">
    <!-- 首屏加载：骨架占位，避免数字从 0 跳变 -->
    <div v-if="loading && !loaded" class="dashboard__grid" aria-label="数据加载中">
      <el-card v-for="n in 4" :key="n" shadow="never" class="dashboard__skeleton-card">
        <el-skeleton :rows="2" animated />
      </el-card>
    </div>

    <!-- 加载失败：保留重试入口，不只靠拦截器 toast -->
    <el-card v-else-if="loadError && !loaded" shadow="never" class="dashboard__error-card">
      <div class="load-error" role="alert">
        <p>数据加载失败，请检查网络后重试。</p>
        <el-button type="primary" :icon="Refresh" :loading="loading" @click="loadData">
          重新加载
        </el-button>
      </div>
    </el-card>

    <template v-else>
      <!-- 刷新失败但有旧数据：明示数据可能过期，不静默装新 -->
      <el-alert
        v-if="loadError"
        class="dashboard__stale"
        type="warning"
        title="刷新失败，下方为上次加载的数据，可能已过期。"
        show-icon
        :closable="false"
        role="alert"
      />
      <div class="dashboard__grid">
        <StatCard
          v-for="card in cards"
          :key="card.label"
          :label="card.label"
          :value="card.value"
          :hint="card.hint"
          :icon="card.icon"
          :tone="card.tone"
        />
      </div>

      <div class="dashboard__charts">
        <TrendChart :data="trend" :loading="chartLoading" :error="trendError" @retry="loadCharts" />
        <CategoryChart
          :data="categories"
          :loading="chartLoading"
          :error="categoryError"
          @retry="loadCharts"
        />
      </div>

      <el-card shadow="never" class="dashboard__welcome">
        <h2>快捷入口</h2>
        <p>管理商品与分类、查看和处理订单（已支付订单可发货）。</p>
        <el-space wrap>
          <el-button type="primary" @click="router.push('/products')">去管理商品</el-button>
          <el-button @click="router.push('/orders')">去处理订单</el-button>
          <el-button :icon="Refresh" :loading="loading || chartLoading" @click="refreshAll">刷新数据</el-button>
          <span v-if="updatedAt" class="dashboard__updated num">更新于 {{ updatedAt }}</span>
        </el-space>
      </el-card>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import type { Component } from 'vue'
import { useRouter } from 'vue-router'
import { CircleCheck, Goods, List, Money, Refresh } from '@element-plus/icons-vue'
import StatCard from './widgets/StatCard.vue'
import TrendChart from './widgets/TrendChart.vue'
import CategoryChart from './widgets/CategoryChart.vue'
import type { StatTone } from './types'
import { getProductTotal, getStats, getStatsCategories, getStatsTrend } from './services'
import { formatMoney, formatTime } from '@/utils/format'
import type { AdminStats, StatsCategoryItem, StatsTrendItem } from '@/types'

interface StatCardData {
  label: string
  value: string
  hint: string
  icon: Component
  tone: StatTone
}

const router = useRouter()
const loading = ref<boolean>(false)
const loaded = ref<boolean>(false)
const loadError = ref<boolean>(false)
const updatedAt = ref<string>('')
const productTotal = ref<number>(0)
const trend = ref<StatsTrendItem[]>([])
const categories = ref<StatsCategoryItem[]>([])
const chartLoading = ref<boolean>(false)
const trendError = ref<boolean>(false)
const categoryError = ref<boolean>(false)
const stats = reactive<AdminStats>({ orderCount: 0, paidOrderCount: 0, totalAmount: 0 })

const cards = computed<StatCardData[]>(() => {
  const paidRate =
    stats.orderCount > 0 ? `${((stats.paidOrderCount / stats.orderCount) * 100).toFixed(1)}%` : '—'
  const avgAmount =
    stats.paidOrderCount > 0 ? `¥${formatMoney(stats.totalAmount / stats.paidOrderCount)}` : '—'
  return [
    { label: '订单总数', value: String(stats.orderCount), hint: '全部状态订单', icon: List, tone: 'primary' },
    { label: '已支付订单', value: String(stats.paidOrderCount), hint: `支付率 ${paidRate}`, icon: CircleCheck, tone: 'success' },
    { label: '成交金额（元）', value: `¥${formatMoney(stats.totalAmount)}`, hint: `已支付单均 ${avgAmount}`, icon: Money, tone: 'warning' },
    { label: '商品总数', value: String(productTotal.value), hint: '含已下架商品', icon: Goods, tone: 'danger' }
  ]
})

async function loadData(): Promise<void> {
  if (loading.value) return
  loading.value = true
  try {
    const [statsData, total] = await Promise.all([getStats(), getProductTotal()])
    stats.orderCount = statsData.orderCount ?? 0
    stats.paidOrderCount = statsData.paidOrderCount ?? 0
    stats.totalAmount = statsData.totalAmount ?? 0
    productTotal.value = total
    loaded.value = true
    loadError.value = false
    updatedAt.value = formatTime(Date.now()).slice(11)
  } catch {
    loadError.value = true
  } finally {
    loading.value = false
  }
}

function refreshAll(): void {
  void loadData()
  void loadCharts()
}

/* 图表数据独立加载：单个接口失败只影响对应图表，不拖垮统计卡 */
async function loadCharts(): Promise<void> {
  if (chartLoading.value) return
  chartLoading.value = true
  const [trendResult, categoryResult] = await Promise.allSettled([
    getStatsTrend(),
    getStatsCategories()
  ])
  if (trendResult.status === 'fulfilled') {
    trend.value = trendResult.value ?? []
    trendError.value = false
  } else {
    trendError.value = true
  }
  if (categoryResult.status === 'fulfilled') {
    categories.value = categoryResult.value ?? []
    categoryError.value = false
  } else {
    categoryError.value = true
  }
  chartLoading.value = false
}

onMounted(() => {
  void loadData()
  void loadCharts()
})
</script>

<style scoped lang="scss" src="./styles/index.scss"></style>
