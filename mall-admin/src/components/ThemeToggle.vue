<template>
  <el-tooltip :content="isDark ? '切换到浅色' : '切换到深色'" placement="bottom">
    <el-button
      class="theme-toggle"
      circle
      :icon="isDark ? Sunny : Moon"
      :aria-label="isDark ? '切换到浅色主题' : '切换到深色主题'"
      :aria-pressed="isDark"
      @click="toggleTheme"
    />
  </el-tooltip>
</template>

<script setup lang="ts">
import { Moon, Sunny } from '@element-plus/icons-vue'
import { useTheme } from '@/composables/useTheme'

const { isDark, toggleTheme } = useTheme()
</script>

<style scoped lang="scss" src="./styles/ThemeToggle.scss"></style>
