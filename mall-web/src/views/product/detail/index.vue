<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft, ShoppingCart, WarningFilled } from '@element-plus/icons-vue'
import ErrorState from '@/components/ErrorState.vue'
import ProductImage from '@/components/ProductImage.vue'
import FavoriteButton from './widgets/FavoriteButton.vue'
import ProductReviews from './widgets/ProductReviews.vue'
import { fetchProduct } from './services'
import { isRequestCanceled } from '@/services/http'
import { addToCart } from '@/stores/cart'
import { formatPrice } from '@/utils/format'
import type { Product } from '@/types'

const route = useRoute()
const router = useRouter()
const product = ref<Product | null>(null)
const loading = ref(false)
const loadError = ref(false)
const count = ref(1)
let controller: AbortController | null = null
let requestSeq = 0

const soldOut = computed<boolean>(() => (product.value?.stock ?? 0) <= 0)
const lowStock = computed<boolean>(
  () => !soldOut.value && (product.value?.stock ?? 0) <= 5
)
/** 销量：有值才显示一行 */
const salesText = computed<string | null>(() => {
  const sales = product.value?.sales
  if (typeof sales !== 'number' || !Number.isFinite(sales) || sales < 0) return null
  return `已售 ${Math.floor(sales).toLocaleString('zh-CN')} 件`
})
/** 详情描述：description 优先，无则 subtitle，再无给占位文案 */
const descriptionText = computed<string>(() => {
  const text = product.value?.description?.trim() || product.value?.subtitle?.trim()
  return text || '暂无详细介绍'
})

async function loadProduct(): Promise<void> {
  const rawId = route.params.id
  const id = Array.isArray(rawId) ? (rawId[0] ?? '') : (rawId ?? '')
  controller?.abort()
  const current = new AbortController()
  controller = current
  const seq = ++requestSeq
  loading.value = true
  loadError.value = false
  count.value = 1
  try {
    const data = await fetchProduct(id, current.signal)
    if (seq !== requestSeq) return
    product.value = data
  } catch (error) {
    if (seq !== requestSeq || isRequestCanceled(error)) return
    product.value = null
    loadError.value = true
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

function onAddToCart(): void {
  if (!product.value || soldOut.value) return
  addToCart(product.value, count.value)
  ElMessage.success({
    message: `已加入购物车：${product.value.name} × ${count.value}`,
    grouping: true,
    duration: 2000
  })
}

/** 立即购买：加入购物车并跳到购物车页 */
function buyNow(): void {
  if (!product.value || soldOut.value) return
  addToCart(product.value, count.value)
  void router.push('/cart')
}

onMounted(() => { void loadProduct() })
watch(() => route.params.id, () => { void loadProduct() })
onBeforeUnmount(() => controller?.abort())
</script>

<template>
  <div>
    <el-button text :icon="ArrowLeft" class="back-btn" @click="router.push('/')">
      返回首页
    </el-button>

    <!-- 骨架与真实布局同构（图 + 信息行），防加载完成跳动 -->
    <el-card
      v-if="loading && !product"
      shadow="never"
      class="detail-card"
      aria-busy="true"
      aria-hidden="true"
    >
      <div class="detail">
        <el-skeleton animated class="detail-image-wrap">
          <template #template>
            <el-skeleton-item variant="image" class="skeleton-image" />
          </template>
        </el-skeleton>
        <div class="detail-info">
          <el-skeleton :rows="5" animated />
        </div>
      </div>
    </el-card>

    <ErrorState v-else-if="loadError" description="商品加载失败或已下架" @retry="loadProduct" />

    <template v-else-if="product">
      <el-card shadow="never" class="detail-card">
        <div class="detail">
          <div class="detail-image-wrap">
            <ProductImage :src="product.imageUrl" :alt="product.name" ratio="square" eager />
          </div>

          <div class="detail-info">
            <h1 class="name">{{ product.name }}</h1>
            <p v-if="product.subtitle" class="subtitle">{{ product.subtitle }}</p>

            <p v-if="soldOut" class="stock-alert stock-alert--out" role="status">
              <el-icon aria-hidden="true"><WarningFilled /></el-icon>
              该商品已售罄，暂时无法购买
            </p>
            <p v-else-if="lowStock" class="stock-alert stock-alert--low" role="status">
              <el-icon aria-hidden="true"><WarningFilled /></el-icon>
              库存紧张，仅剩 {{ product.stock }} 件
            </p>

            <dl class="meta">
              <div class="row">
                <dt class="label">价格</dt>
                <dd class="price">{{ formatPrice(product.price) }}</dd>
              </div>
              <div class="row">
                <dt class="label">分类</dt>
                <dd>{{ product.categoryName || '-' }}</dd>
              </div>
              <div class="row">
                <dt class="label">库存</dt>
                <dd>{{ soldOut ? '已售罄' : `${product.stock} 件` }}</dd>
              </div>
              <div v-if="salesText" class="row">
                <dt class="label">销量</dt>
                <dd>{{ salesText }}</dd>
              </div>
            </dl>

            <div class="row">
              <span class="label" aria-hidden="true">数量</span>
              <el-input-number
                v-model="count"
                :min="1"
                :max="Math.max(1, product.stock)"
                :disabled="soldOut"
                label="购买数量"
              />
              <span v-if="!soldOut && count >= product.stock" class="count-hint">
                已达库存上限
              </span>
            </div>

            <div class="actions">
              <el-button
                size="large"
                :icon="ShoppingCart"
                :disabled="soldOut"
                @click="onAddToCart"
              >
                加入购物车
              </el-button>
              <el-button type="primary" size="large" :disabled="soldOut" @click="buyNow">
                {{ soldOut ? '已售罄' : '立即购买' }}
              </el-button>
              <FavoriteButton :key="product.id" :product-id="product.id" />
            </div>
          </div>
        </div>
      </el-card>

      <!-- 商品详情描述：description 优先，无则 subtitle / 占位文案 -->
      <el-card shadow="never" class="section-card">
        <h2 class="section-title">商品详情</h2>
        <p class="description">{{ descriptionText }}</p>
      </el-card>

      <ProductReviews :key="product.id" :product-id="product.id" />
    </template>

    <el-empty v-else-if="!loading" description="商品不存在或已下架">
      <el-button type="primary" @click="router.push('/')">返回首页</el-button>
    </el-empty>
  </div>
</template>

<style scoped lang="scss" src="./styles/index.scss"></style>
