<script setup lang="ts">
import { ref, watch } from 'vue'
import { ArrowDown, ArrowUp } from '@element-plus/icons-vue'
import { fetchTimeline } from '../services'
import { formatTime } from '@/utils/format'
import type { TimelineNode } from '@/types'

const props = defineProps<{ orderId: number; orderNo: string; status: string }>()

const expanded = ref(false)
const loading = ref(false)
const loadError = ref(false)
const nodes = ref<TimelineNode[]>([])
// 已成功加载过才算缓存；失败不缓存，收起再展开会重试
const loaded = ref(false)

async function load(): Promise<void> {
  if (loading.value) return
  loading.value = true
  loadError.value = false
  try {
    nodes.value = await fetchTimeline(props.orderId)
    loaded.value = true
  } catch {
    // 错误已由拦截器提示，这里保留内联重试入口
    loadError.value = true
  } finally {
    loading.value = false
  }
}

/** 展开时才请求，之后用缓存；失败状态下展开会重新请求 */
function toggle(): void {
  expanded.value = !expanded.value
  if (expanded.value && !loaded.value) void load()
}

// 订单状态变化（支付/取消/退款后列表刷新）使缓存失效：展开中直接重拉，收起则下次展开重拉
watch(
  () => props.status,
  () => {
    if (!loaded.value && !loadError.value) return
    loaded.value = false
    if (expanded.value) void load()
  }
)
</script>

<template>
  <div class="timeline">
    <el-button
      text
      size="small"
      :icon="expanded ? ArrowUp : ArrowDown"
      :aria-expanded="expanded"
      :aria-label="`${expanded ? '收起' : '查看'}订单 ${orderNo} 的进度`"
      @click="toggle"
    >
      {{ expanded ? '收起进度' : '查看进度' }}
    </el-button>

    <div v-if="expanded" class="timeline-body">
      <el-skeleton v-if="loading" :rows="2" animated />
      <div v-else-if="loadError" class="timeline-error" role="alert">
        <span>进度加载失败</span>
        <el-button text type="primary" size="small" @click="load">重新加载</el-button>
      </div>
      <p v-else-if="nodes.length === 0" class="timeline-empty">暂无进度记录</p>
      <!-- active = 节点数：已发生的节点全部为完成态 -->
      <el-steps
        v-else
        direction="vertical"
        :active="nodes.length"
        finish-status="success"
        class="timeline-steps"
      >
        <el-step
          v-for="(node, index) in nodes"
          :key="`${node.status}-${index}`"
          :title="node.label"
          :description="formatTime(node.time)"
        />
      </el-steps>
    </div>
  </div>
</template>

<style scoped lang="scss" src="../styles/OrderTimeline.scss"></style>
