<script setup lang="ts">
import ProductImage from '@/components/ProductImage.vue'
import { formatPrice } from '@/utils/format'
import type { CartItem } from '@/types'

defineProps<{ item: CartItem }>()
defineEmits<{
  changeCount: [productId: number, count: number]
  remove: [item: CartItem]
}>()
</script>

<template>
  <li class="cart-item">
    <div class="thumb-wrap">
      <ProductImage :src="item.imageUrl" placeholder="无图" ratio="square" />
    </div>
    <div class="item-info">
      <div class="item-name" :title="item.name">{{ item.name }}</div>
      <div class="item-price">
        <span class="visually-hidden">单价</span>{{ formatPrice(item.price) }}
      </div>
    </div>
    <el-input-number
      :model-value="item.count"
      :min="1"
      size="small"
      :label="`${item.name}数量`"
      @change="(value: number | undefined) => $emit('changeCount', item.productId, value ?? 1)"
    />
    <div class="item-subtotal">
      <span class="visually-hidden">小计</span>{{ formatPrice(item.price * item.count) }}
    </div>
    <el-button
      type="danger"
      text
      :aria-label="`删除购物车中的${item.name}`"
      @click="$emit('remove', item)"
    >
      删除
    </el-button>
  </li>
</template>

<style scoped lang="scss" src="../styles/CartItemRow.scss"></style>
