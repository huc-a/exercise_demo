<script setup lang="ts">
// 请求失败状态：说明 + 重试按钮（错误详情已由 http 拦截器 toast）。
withDefaults(defineProps<{ description?: string }>(), {
  description: '加载失败，请检查网络后重试'
})
defineEmits<{ retry: [] }>()
</script>

<template>
  <el-empty :description="description" role="alert">
    <el-button type="primary" @click="$emit('retry')">重新加载</el-button>
  </el-empty>
</template>
