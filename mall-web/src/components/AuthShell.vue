<script setup lang="ts">
defineProps<{ title: string }>()
</script>

<template>
  <div class="auth-wrap">
    <el-card shadow="never" class="auth-card">
      <h1 class="auth-title">{{ title }}</h1>
      <slot />
    </el-card>
  </div>
</template>

<style scoped lang="scss" src="./styles/AuthShell.scss"></style>
