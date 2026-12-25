<template>
  <el-image
    v-if="src"
    lazy
    :src="src"
    :alt="alt"
    :preview-src-list="preview ? [src] : undefined"
    preview-teleported
    fit="cover"
    class="product-thumb"
    :class="`product-thumb--${size}`"
  >
    <template #error>
      <span class="product-thumb__placeholder" role="img" :aria-label="`${alt}加载失败`">
        无图
      </span>
    </template>
    <template #placeholder>
      <span class="product-thumb__placeholder" aria-hidden="true">加载中</span>
    </template>
  </el-image>
  <span
    v-else
    class="product-thumb__placeholder"
    :class="`product-thumb--${size}`"
    role="img"
    :aria-label="`${alt}暂无图片`"
  >
    无图
  </span>
</template>

<script setup lang="ts">
/** 商品图：固定 1:1 + object-fit cover，lazy 加载，失败/空占位（表格与订单明细共用） */
withDefaults(
  defineProps<{ src: string | null; alt?: string; size?: 'sm' | 'md'; preview?: boolean }>(),
  { alt: '商品图片', size: 'md', preview: false }
)
</script>

<style scoped lang="scss" src="./styles/ProductThumb.scss"></style>
