<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { Picture } from '@element-plus/icons-vue'

// 商品图片：固定宽高比容器 + 原生 img（lazy/async 解码），全站统一。
// 空 URL 不发请求；加载失败显示占位；容器先占位（aspect-ratio + 灰底）防布局跳动。
const props = withDefaults(
  defineProps<{
    src: string | null
    /** 图片替代文本；纯装饰场景传空字符串（名称已在相邻文本/按钮标签中） */
    alt?: string
    placeholder?: string
    /** card=4:3（商品卡）、square=1:1（详情/缩略图）、fill=撑满父容器 */
    ratio?: 'card' | 'square' | 'fill'
    /** 首屏大图可 eager，其余默认 lazy */
    eager?: boolean
  }>(),
  { alt: '', placeholder: '暂无图片', ratio: 'fill', eager: false }
)

const failed = ref(false)
const loaded = ref(false)

// 去空白后的有效地址；空串/纯空格视为无图，不请求
const url = computed<string>(() => props.src?.trim() ?? '')
const showImage = computed<boolean>(() => url.value !== '' && !failed.value)

watch(url, () => {
  failed.value = false
  loaded.value = false
})
</script>

<template>
  <div class="product-image" :class="`product-image--${ratio}`">
    <img
      v-if="showImage"
      :src="url"
      :alt="alt"
      class="product-image__img"
      :class="{ 'is-loaded': loaded }"
      :loading="eager ? 'eager' : 'lazy'"
      decoding="async"
      @load="loaded = true"
      @error="failed = true"
    />
    <div
      v-else
      class="product-image__placeholder"
      role="img"
      :aria-label="alt ? `${alt}（${placeholder}）` : placeholder"
    >
      <el-icon class="product-image__icon" aria-hidden="true"><Picture /></el-icon>
      <span>{{ placeholder }}</span>
    </div>
  </div>
</template>

<style scoped lang="scss" src="./styles/ProductImage.scss"></style>
