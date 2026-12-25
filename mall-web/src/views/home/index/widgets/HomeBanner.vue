<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, type Component } from 'vue'
import { Goods, Ticket, TrendCharts } from '@element-plus/icons-vue'
import type { Category } from '@/types'

// 首页轮播：3 张活动卡（CSS 渐变 + 文案，不依赖外部图片，双主题走 Token）。
// 点击行为由父级处理：新品→对应分类、优惠券→/coupons、热门→滚到热门区。
const props = defineProps<{ categories: Category[] }>()
defineEmits<{ action: [kind: 'new' | 'coupons' | 'hot'] }>()

interface Slide {
  kind: 'new' | 'coupons' | 'hot'
  tag: string
  title: string
  desc: string
  cta: string
  icon: Component
  theme: string
}

const slides = computed<Slide[]>(() => {
  const first = props.categories[0]
  return [
    {
      kind: 'new',
      tag: '新品上市',
      title: first ? `${first.name}精选上新` : '新品好物上新',
      desc: '当季新品陆续到店，先睹为快',
      cta: '去逛逛',
      icon: Goods,
      theme: 'banner-slide--brand'
    },
    {
      kind: 'coupons',
      tag: '优惠券',
      title: '领券下单更划算',
      desc: '满减券限量发放，结算时直接抵扣',
      cta: '去领券',
      icon: Ticket,
      theme: 'banner-slide--info'
    },
    {
      kind: 'hot',
      tag: '热门推荐',
      title: '大家都在买',
      desc: '按销量排行的热门好物，一键直达',
      cta: '看热门',
      icon: TrendCharts,
      theme: 'banner-slide--success'
    }
  ]
})

// 尊重系统「减少动态效果」：关掉自动播放，仍可手动切换
const autoplay = ref(true)
let media: MediaQueryList | null = null
function onMotionChange(event: MediaQueryListEvent): void {
  autoplay.value = !event.matches
}
onMounted(() => {
  media = window.matchMedia('(prefers-reduced-motion: reduce)')
  autoplay.value = !media.matches
  media.addEventListener('change', onMotionChange)
})
onBeforeUnmount(() => media?.removeEventListener('change', onMotionChange))
</script>

<template>
  <section class="home-banner" aria-label="活动推荐">
    <el-carousel
      height="100%"
      :interval="4000"
      :autoplay="autoplay"
      pause-on-hover
      arrow="hover"
      trigger="click"
    >
      <el-carousel-item v-for="slide in slides" :key="slide.kind">
        <button
          type="button"
          class="banner-slide"
          :class="slide.theme"
          :aria-label="`${slide.title}，${slide.cta}`"
          @click="$emit('action', slide.kind)"
        >
          <span class="banner-text">
            <span class="banner-tag">{{ slide.tag }}</span>
            <span class="banner-title">{{ slide.title }}</span>
            <span class="banner-desc">{{ slide.desc }}</span>
            <span class="banner-cta">{{ slide.cta }} →</span>
          </span>
          <el-icon class="banner-icon" aria-hidden="true">
            <component :is="slide.icon" />
          </el-icon>
        </button>
      </el-carousel-item>
    </el-carousel>
  </section>
</template>

<style scoped lang="scss" src="../styles/HomeBanner.scss"></style>
