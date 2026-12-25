<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { ArrowLeft, ArrowRight, TrendCharts } from '@element-plus/icons-vue'
import ProductCard from './ProductCard.vue'
import { fetchHotProducts } from '../services'
import { isRequestCanceled } from '@/services/http'
import type { Product } from '@/types'

// 热门推荐：独立加载，失败/为空时整区静默隐藏，不阻塞下方主列表。
defineEmits<{ open: [product: Product]; addToCart: [product: Product] }>()

const HOT_LIMIT = 8
const products = ref<Product[]>([])
const loading = ref(true)
const scroller = ref<HTMLElement | null>(null)
let controller: AbortController | null = null

async function loadHot(): Promise<void> {
  controller?.abort()
  const current = new AbortController()
  controller = current
  try {
    const data = await fetchHotProducts(HOT_LIMIT, current.signal)
    products.value = Array.isArray(data) ? data : []
  } catch (error) {
    if (!isRequestCanceled(error)) products.value = []
  } finally {
    if (controller === current) loading.value = false
  }
}

/** 左右按钮横滑一屏（尊重减少动态效果） */
function scrollByPage(direction: 1 | -1): void {
  const el = scroller.value
  if (!el) return
  const reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  el.scrollBy({ left: direction * el.clientWidth * 0.8, behavior: reduce ? 'auto' : 'smooth' })
}

onMounted(() => { void loadHot() })
onBeforeUnmount(() => controller?.abort())
</script>

<template>
  <section
    v-if="loading || products.length > 0"
    id="hot-products"
    class="hot"
    aria-label="热门推荐"
  >
    <div class="hot-head">
      <h2 class="hot-title">
        <el-icon class="hot-title-icon" aria-hidden="true"><TrendCharts /></el-icon>
        热门推荐
        <span class="hot-subtitle">按销量排行</span>
      </h2>
      <div v-if="products.length > 0" class="hot-nav">
        <el-button
          circle
          :icon="ArrowLeft"
          aria-label="热门商品向左滚动"
          @click="scrollByPage(-1)"
        />
        <el-button
          circle
          :icon="ArrowRight"
          aria-label="热门商品向右滚动"
          @click="scrollByPage(1)"
        />
      </div>
    </div>

    <!-- 加载骨架：与卡片同宽，加载完成不跳动 -->
    <div v-if="loading" class="hot-scroller" aria-busy="true" aria-hidden="true">
      <div v-for="n in 4" :key="n" class="hot-item">
        <div class="hot-skeleton">
          <el-skeleton animated>
            <template #template>
              <el-skeleton-item variant="image" class="hot-skeleton-image" />
              <div class="hot-skeleton-lines">
                <el-skeleton-item variant="text" />
                <el-skeleton-item variant="text" class="hot-skeleton-short" />
              </div>
            </template>
          </el-skeleton>
        </div>
      </div>
    </div>

    <div v-else ref="scroller" class="hot-scroller" tabindex="0" aria-label="热门商品横向列表">
      <div v-for="product in products" :key="product.id" class="hot-item">
        <ProductCard
          :product="product"
          @open="$emit('open', $event)"
          @add-to-cart="$emit('addToCart', $event)"
        />
      </div>
    </div>
  </section>
</template>

<style scoped lang="scss" src="../styles/HotProducts.scss"></style>
