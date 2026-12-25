<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import ErrorState from '@/components/ErrorState.vue'
import HomeBanner from './widgets/HomeBanner.vue'
import HomeToolbar from './widgets/HomeToolbar.vue'
import HotProducts from './widgets/HotProducts.vue'
import ProductCard from './widgets/ProductCard.vue'
import { useProducts } from './composables/useProducts'
import { addToCart } from '@/stores/cart'
import type { Product } from '@/types'

const router = useRouter()
const {
  categories, products, total, loading, loadError,
  page, size, categoryId, keyword,
  loadAll, selectCategory, onKeywordInput, searchNow, onPageChange, clearFilters
} = useProducts()

const hasFilter = computed<boolean>(
  () => categoryId.value !== null || keyword.value.trim() !== ''
)
const emptyText = computed<string>(() =>
  hasFilter.value ? '没有找到符合条件的商品' : '暂时没有商品'
)

function goDetail(product: Product): void {
  void router.push(`/product/${product.id}`)
}

function onAddToCart(product: Product): void {
  if (product.stock <= 0) {
    ElMessage.warning('该商品已售罄')
    return
  }
  addToCart(product, 1)
  // 成功反馈：toast（同文案合并，避免连点刷屏）
  ElMessage.success({ message: `已加入购物车：${product.name}`, grouping: true, duration: 2000 })
}

/** Banner 点击：新品→首个分类、优惠券→领券页、热门→滚到热门区（无热门区时回全部） */
function onBannerAction(kind: 'new' | 'coupons' | 'hot'): void {
  if (kind === 'coupons') {
    void router.push('/coupons')
  } else if (kind === 'new') {
    selectCategory(categories.value[0]?.id ?? null)
  } else {
    const target = document.getElementById('hot-products')
    if (target) {
      const reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches
      target.scrollIntoView({ behavior: reduce ? 'auto' : 'smooth', block: 'start' })
    } else {
      selectCategory(null)
    }
  }
}

function handlePageChange(next: number): void {
  onPageChange(next)
  const reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  window.scrollTo({ top: 0, behavior: reduce ? 'auto' : 'smooth' })
}

onMounted(() => { void loadAll() })
</script>

<template>
  <div>
    <h1 class="visually-hidden">商品列表</h1>
    <HomeBanner :categories="categories" @action="onBannerAction" />
    <HomeToolbar
      v-model:keyword="keyword"
      :categories="categories"
      :category-id="categoryId"
      @select-category="selectCategory"
      @keyword-input="onKeywordInput"
      @search="searchNow"
    />

    <!-- 热门推荐：独立加载，失败静默隐藏，不阻塞主列表 -->
    <HotProducts @open="goDetail" @add-to-cart="onAddToCart" />

    <!-- 结果数播报（读屏） -->
    <p class="visually-hidden" aria-live="polite">
      {{ loading ? '正在加载商品' : `共 ${total} 件商品` }}
    </p>

    <!-- 首次加载骨架屏：与真实卡片同宽高比，避免加载完成跳动 -->
    <div
      v-if="loading && products.length === 0"
      class="grid"
      aria-busy="true"
      aria-hidden="true"
    >
      <div v-for="n in 8" :key="n" class="skeleton-card">
        <el-skeleton animated>
          <template #template>
            <el-skeleton-item variant="image" class="skeleton-image" />
            <div class="skeleton-lines">
              <el-skeleton-item variant="text" />
              <el-skeleton-item variant="text" class="skeleton-short" />
              <el-skeleton-item variant="button" class="skeleton-button" />
            </div>
          </template>
        </el-skeleton>
      </div>
    </div>

    <ErrorState v-else-if="loadError" @retry="loadAll" />

    <template v-else>
      <div v-loading="loading" class="grid" :aria-busy="loading">
        <ProductCard
          v-for="product in products"
          :key="product.id"
          :product="product"
          @open="goDetail"
          @add-to-cart="onAddToCart"
        />
      </div>
      <el-empty v-if="!loading && products.length === 0" :description="emptyText">
        <el-button v-if="hasFilter" type="primary" @click="clearFilters">
          清除筛选
        </el-button>
      </el-empty>
    </template>

    <nav v-if="total > size" class="pagination" aria-label="商品列表分页">
      <el-pagination
        background
        layout="prev, pager, next"
        :pager-count="5"
        :total="total"
        :page-size="size"
        :current-page="page"
        @current-change="handlePageChange"
      />
    </nav>
  </div>
</template>

<style scoped lang="scss" src="./styles/index.scss"></style>
