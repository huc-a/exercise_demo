<template>
  <el-card shadow="never" class="stat-card">
    <div class="stat-card__icon" :class="`stat-card__icon--${tone}`" aria-hidden="true">
      <el-icon><component :is="icon" /></el-icon>
    </div>
    <div class="stat-card__info">
      <div class="stat-card__label">{{ label }}</div>
      <div class="stat-card__value num">{{ value }}</div>
      <div class="stat-card__hint">{{ hint }}</div>
    </div>
  </el-card>
</template>

<script setup lang="ts">
import type { Component } from 'vue'

import type { StatTone } from '../types'

defineProps<{ label: string; value: string; hint: string; icon: Component; tone: StatTone }>()
</script>

<style scoped lang="scss" src="../styles/StatCard.scss"></style>
