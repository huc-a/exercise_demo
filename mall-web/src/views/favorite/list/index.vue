<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import ErrorState from '@/components/ErrorState.vue'
import FavoriteCard from './widgets/FavoriteCard.vue'
import { fetchFavorites, removeFavorite, type FavoriteProduct } from './services'
import { isRequestCanceled } from '@/services/http'
import { addToCart } from '@/stores/cart'

const PAGE_SIZE = 12

const router = useRouter()
const favorites = ref<FavoriteProduct[]>([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)
const loadError = ref(false)
const removingId = ref<number | null>(null)
let controller: AbortController | null = null
let refillTimer: ReturnType<typeof setTimeout> | null = null

async function loadFavorites(): Promise<void> {
  controller?.abort()
  const current = new AbortController()
  controller = current
  loading.value = true
  loadError.value = false
  try {
    const result = await fetchFavorites(page.value, PAGE_SIZE, current.signal)
    favorites.value = result.records
    total.value = result.total
  } catch (error) {
    if (isRequestCanceled(error)) return
    favorites.value = []
    total.value = 0
    loadError.value = true
  } finally {
    if (controller === current) loading.value = false
  }
}

function onPageChange(next: number): void {
  page.value = next
  void loadFavorites()
}

function openProduct(product: FavoriteProduct): void {
  void router.push(`/product/${product.id}`)
}

function handleAddToCart(product: FavoriteProduct): void {
  addToCart({
    id: product.id,
    name: product.name,
    subtitle: null,
    price: product.price,
    stock: product.stock ?? 0,
    categoryId: 0,
    categoryName: null,
    imageUrl: product.imageUrl,
    status: 1,
    sales: product.sales
  })
  ElMessage.success('已加入购物车')
}

async function handleRemove(product: FavoriteProduct): Promise<void> {
  if (removingId.value !== null) return
  try {
    await ElMessageBox.confirm(`确定要取消收藏「${product.name}」吗？`, '取消收藏', {
      confirmButtonText: '确定取消',
      cancelButtonText: '再想想',
      type: 'warning',
      closeOnClickModal: false
    })
  } catch {
    return
  }
  removingId.value = product.id
  try {
    await removeFavorite(product.id)
    ElMessage.success('已取消收藏')
    // 先本地移除（带离开动画），再按需补齐本页
    favorites.value = favorites.value.filter((item) => item.id !== product.id)
    total.value = Math.max(0, total.value - 1)
    if (favorites.value.length === 0 && page.value > 1) {
      page.value -= 1
      void loadFavorites()
    } else if (total.value > page.value * PAGE_SIZE) {
      refillTimer = setTimeout(() => { void loadFavorites() }, 300)
    }
  } catch {
    // 错误已由拦截器提示，列表保持不变
  } finally {
    removingId.value = null
  }
}

onMounted(() => { void loadFavorites() })
onBeforeUnmount(() => {
  controller?.abort()
  if (refillTimer) clearTimeout(refillTimer)
})
</script>

<template>
  <div>
    <div class="page-head">
      <h1 class="page-title">我的收藏</h1>
      <el-button text :icon="Refresh" :loading="loading" :disabled="loading" @click="loadFavorites">
        刷新
      </el-button>
    </div>

    <div v-if="loading && favorites.length === 0" class="grid" aria-busy="true" aria-hidden="true">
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

    <ErrorState v-else-if="loadError" @retry="loadFavorites" />

    <div v-else v-loading="loading" :aria-busy="loading">
      <el-empty v-if="!loading && favorites.length === 0" description="还没有收藏的商品">
        <el-button type="primary" @click="router.push('/')">去首页逛逛</el-button>
      </el-empty>

      <TransitionGroup v-else name="favorite" tag="div" class="grid">
        <FavoriteCard
          v-for="product in favorites"
          :key="product.id"
          :product="product"
          :removing="removingId === product.id"
          @open="openProduct"
          @add-to-cart="handleAddToCart"
          @remove="handleRemove"
        />
      </TransitionGroup>

      <div v-if="total > PAGE_SIZE" class="pagination">
        <el-pagination
          background
          layout="prev, pager, next"
          :total="total"
          :page-size="PAGE_SIZE"
          :current-page="page"
          :disabled="loading"
          @current-change="onPageChange"
        />
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss" src="./styles/index.scss"></style>
