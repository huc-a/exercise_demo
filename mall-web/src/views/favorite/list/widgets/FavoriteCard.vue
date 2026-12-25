<script setup lang="ts">
import { computed } from 'vue'
import { Delete, ShoppingCart } from '@element-plus/icons-vue'
import ProductImage from '@/components/ProductImage.vue'
import { formatPrice } from '@/utils/format'
import type { FavoriteProduct } from '../services'

const props = defineProps<{ product: FavoriteProduct; removing: boolean }>()
defineEmits<{
  open: [product: FavoriteProduct]
  addToCart: [product: FavoriteProduct]
  remove: [product: FavoriteProduct]
}>()

const soldOut = computed<boolean>(() => props.product.stock !== null && props.product.stock <= 0)
</script>

<template>
  <el-card shadow="hover" class="favorite-card">
    <button
      type="button"
      class="image-wrap"
      :aria-label="`查看商品详情：${product.name}`"
      @click="$emit('open', product)"
    >
      <ProductImage :src="product.imageUrl" ratio="card" />
    </button>
    <div class="product-info">
      <h2 class="product-name-wrap">
        <button
          type="button"
          class="product-name"
          :title="product.name"
          @click="$emit('open', product)"
        >
          {{ product.name }}
        </button>
      </h2>
      <div class="product-meta">
        <span class="price">{{ formatPrice(product.price) }}</span>
        <span v-if="soldOut" class="meta-text meta-text--out">已售罄</span>
        <span v-else-if="product.sales != null" class="meta-text">已售 {{ product.sales }}</span>
      </div>
      <div class="actions">
        <el-button
          type="primary"
          class="add-btn"
          :icon="ShoppingCart"
          :disabled="soldOut || removing"
          :aria-label="soldOut ? `${product.name}已售罄` : `将${product.name}加入购物车`"
          @click="$emit('addToCart', product)"
        >
          {{ soldOut ? '已售罄' : '加入购物车' }}
        </el-button>
        <el-button
          :icon="Delete"
          :loading="removing"
          :disabled="removing"
          :aria-label="`取消收藏${product.name}`"
          @click="$emit('remove', product)"
        >
          取消收藏
        </el-button>
      </div>
    </div>
  </el-card>
</template>

<style scoped lang="scss" src="../styles/FavoriteCard.scss"></style>
