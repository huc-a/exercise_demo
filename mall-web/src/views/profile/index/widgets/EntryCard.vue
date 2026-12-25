<script setup lang="ts">
import type { Component } from 'vue'
import { ArrowRight } from '@element-plus/icons-vue'

// 个人中心入口卡：整卡为链接，键盘可达；统计数有值才显示
defineProps<{
  to: string
  label: string
  description: string
  icon: Component
  count?: number | null
}>()
</script>

<template>
  <router-link :to="to" class="entry-card">
    <span class="entry-icon" aria-hidden="true">
      <el-icon><component :is="icon" /></el-icon>
    </span>
    <span class="entry-body">
      <span class="entry-label">{{ label }}</span>
      <span class="entry-desc">{{ description }}</span>
    </span>
    <span v-if="count != null" class="entry-count">{{ count }}</span>
    <el-icon class="entry-arrow" aria-hidden="true"><ArrowRight /></el-icon>
  </router-link>
</template>

<style scoped lang="scss" src="../styles/EntryCard.scss"></style>
