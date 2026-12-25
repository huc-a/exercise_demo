<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import ErrorState from '@/components/ErrorState.vue'
import ReviewForm from './ReviewForm.vue'
import { fetchReviews } from '../services'
import { isRequestCanceled } from '@/services/http'
import { formatTime } from '@/utils/format'
import type { Review } from '@/types'

// 评价区：平均分 + 分页列表 + 发表表单。加载/空/失败状态齐全，
// 失败只影响本区（重试按钮），不阻塞商品信息。
const props = defineProps<{ productId: number }>()

const PAGE_SIZE = 5
const reviews = ref<Review[]>([])
const total = ref(0)
const avgRating = ref(0)
const page = ref(1)
const loading = ref(false)
const loadError = ref(false)
let controller: AbortController | null = null
let requestSeq = 0

const avgText = computed<string>(() =>
  total.value > 0 && avgRating.value > 0 ? avgRating.value.toFixed(1) : '暂无评分'
)

/** 头像占位：用户名首字符（中文取首字、英文大写） */
function initial(username: string): string {
  const name = username?.trim() ?? ''
  return name === '' ? '匿' : name.charAt(0).toUpperCase()
}

async function loadReviews(): Promise<void> {
  controller?.abort()
  const current = new AbortController()
  controller = current
  const seq = ++requestSeq
  loading.value = true
  loadError.value = false
  try {
    const data = await fetchReviews(props.productId, page.value, PAGE_SIZE, current.signal)
    if (seq !== requestSeq) return
    reviews.value = data?.records ?? []
    total.value = data?.total ?? 0
    avgRating.value = typeof data?.avgRating === 'number' ? data.avgRating : 0
  } catch (error) {
    if (seq !== requestSeq || isRequestCanceled(error)) return
    reviews.value = []
    loadError.value = true
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

function onPageChange(next: number): void {
  page.value = next
  void loadReviews()
}

/** 发表成功后回第一页刷新（平均分随列表一并更新） */
function onSubmitted(): void {
  page.value = 1
  void loadReviews()
}

onMounted(() => { void loadReviews() })
watch(
  () => props.productId,
  () => {
    page.value = 1
    void loadReviews()
  }
)
onBeforeUnmount(() => controller?.abort())
</script>

<template>
  <el-card shadow="never" class="reviews-card">
    <div class="reviews-head">
      <h2 class="reviews-title">商品评价</h2>
      <div class="reviews-avg" aria-live="polite">
        <el-rate
          :model-value="avgRating"
          disabled
          allow-half
          class="avg-rate"
          :aria-label="`平均评分 ${avgText}`"
        />
        <span class="avg-score">{{ avgText }}</span>
        <span v-if="total > 0" class="avg-count">共 {{ total }} 条评价</span>
      </div>
    </div>

    <!-- 首次加载骨架 -->
    <div v-if="loading && reviews.length === 0" aria-busy="true" aria-hidden="true">
      <el-skeleton v-for="n in 3" :key="n" animated class="review-skeleton">
        <template #template>
          <div class="review-skeleton-row">
            <el-skeleton-item variant="circle" class="review-skeleton-avatar" />
            <el-skeleton-item variant="text" class="review-skeleton-line" />
          </div>
          <el-skeleton-item variant="text" />
        </template>
      </el-skeleton>
    </div>

    <ErrorState
      v-else-if="loadError"
      description="评价加载失败，请稍后再试"
      @retry="loadReviews"
    />

    <template v-else>
      <div v-loading="loading" :aria-busy="loading">
        <el-empty
          v-if="!loading && reviews.length === 0"
          description="暂无评价，来发表第一条吧"
        />
        <ul v-else class="review-list">
          <li v-for="review in reviews" :key="review.id" class="review-item">
            <span class="review-avatar" aria-hidden="true">{{ initial(review.username) }}</span>
            <div class="review-body">
              <div class="review-meta">
                <span class="review-user">{{ review.username || '匿名用户' }}</span>
                <el-rate
                  :model-value="review.rating"
                  disabled
                  class="review-rate"
                  :aria-label="`评分 ${review.rating} 分`"
                />
                <time class="review-time">{{ formatTime(review.createTime) }}</time>
              </div>
              <p class="review-content">{{ review.content }}</p>
            </div>
          </li>
        </ul>
      </div>
      <nav v-if="total > PAGE_SIZE" class="reviews-pagination" aria-label="评价分页">
        <el-pagination
          background
          layout="prev, pager, next"
          :pager-count="5"
          :total="total"
          :page-size="PAGE_SIZE"
          :current-page="page"
          @current-change="onPageChange"
        />
      </nav>
    </template>

    <ReviewForm :product-id="productId" @submitted="onSubmitted" />
  </el-card>
</template>

<style scoped lang="scss" src="../styles/ProductReviews.scss"></style>
