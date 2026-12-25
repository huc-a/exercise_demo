<template>
  <el-card shadow="never" class="chart-card">
    <div class="chart-card__head">
      <h2>分类销售额占比</h2>
      <span class="chart-card__hint">按成交金额</span>
    </div>
    <el-skeleton v-if="loading" :rows="5" animated />
    <div v-else-if="error" class="load-error" role="alert">
      <p>分类数据加载失败。</p>
      <el-button type="primary" :icon="Refresh" @click="emit('retry')">重新加载</el-button>
    </div>
    <el-empty v-else-if="data.length === 0" description="暂无分类销售数据" :image-size="80" />
    <div
      v-else
      ref="chartRef"
      class="chart-card__canvas"
      role="img"
      aria-label="各分类销售额占比饼图"
    />
  </el-card>
</template>

<script setup lang="ts">
import { watch } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import type { EChartsOption } from 'echarts'
import { useChart } from '../composables/useChart'
import type { ChartPalette } from '../composables/useChart'
import { formatMoney } from '@/utils/format'
import type { StatsCategoryItem } from '@/types'

const props = defineProps<{ data: StatsCategoryItem[]; loading: boolean; error: boolean }>()
const emit = defineEmits<{ retry: [] }>()

function buildOption(p: ChartPalette): EChartsOption {
  return {
    color: [p.primary, p.success, p.warning, p.danger, p.info],
    tooltip: {
      trigger: 'item',
      backgroundColor: p.surface,
      borderColor: p.border,
      textStyle: { color: p.textPrimary },
      formatter: (params: unknown): string => {
        const item = params as { name: string; value: number; percent: number; marker: string }
        const row = props.data.find((d) => d.categoryName === item.name)
        return `${item.marker}${item.name}<br/>销售额：¥${formatMoney(item.value)}（${item.percent}%）<br/>订单数：${row?.orderCount ?? 0} 单`
      }
    },
    legend: {
      bottom: 0,
      textStyle: { color: p.textSecondary },
      icon: 'circle'
    },
    series: [
      {
        name: '分类销售额',
        type: 'pie',
        radius: ['42%', '68%'],
        center: ['50%', '46%'],
        avoidLabelOverlap: true,
        itemStyle: { borderColor: p.surface, borderWidth: 2, borderRadius: 4 },
        label: { color: p.textPrimary, formatter: '{b} {d}%' },
        labelLine: { lineStyle: { color: p.border } },
        data: props.data.map((d) => ({ name: d.categoryName, value: d.amount }))
      }
    ]
  }
}

const { chartRef, render } = useChart(buildOption)
watch(() => props.data, () => requestAnimationFrame(render), { deep: true })
</script>

<style scoped lang="scss" src="../styles/CategoryChart.scss"></style>
