<template>
  <el-card shadow="never" class="chart-card">
    <div class="chart-card__head">
      <h2>近 7 天销售趋势</h2>
      <span class="chart-card__hint">柱：订单数 · 线：销售额</span>
    </div>
    <el-skeleton v-if="loading" :rows="5" animated />
    <div v-else-if="error" class="load-error" role="alert">
      <p>趋势数据加载失败。</p>
      <el-button type="primary" :icon="Refresh" @click="emit('retry')">重新加载</el-button>
    </div>
    <el-empty v-else-if="data.length === 0" description="近 7 天暂无订单数据" :image-size="80" />
    <div
      v-else
      ref="chartRef"
      class="chart-card__canvas"
      role="img"
      aria-label="近 7 天订单数与销售额趋势图"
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
import type { StatsTrendItem } from '@/types'

const props = defineProps<{ data: StatsTrendItem[]; loading: boolean; error: boolean }>()
const emit = defineEmits<{ retry: [] }>()

function buildOption(p: ChartPalette): EChartsOption {
  const dates = props.data.map((d) => d.date.slice(5))
  return {
    color: [p.primary, p.warning],
    tooltip: {
      trigger: 'axis',
      backgroundColor: p.surface,
      borderColor: p.border,
      textStyle: { color: p.textPrimary },
      formatter: (params: unknown): string => {
        const list = params as Array<{ name: string; seriesName: string; value: number; marker: string }>
        const lines = list.map((item) =>
          item.seriesName === '销售额'
            ? `${item.marker}${item.seriesName}：¥${formatMoney(item.value)}`
            : `${item.marker}${item.seriesName}：${item.value} 单`
        )
        return [list[0]?.name ?? '', ...lines].join('<br/>')
      }
    },
    legend: { top: 0, right: 0, textStyle: { color: p.textSecondary } },
    grid: { left: 8, right: 8, top: 36, bottom: 0, containLabel: true },
    xAxis: {
      type: 'category',
      data: dates,
      axisLabel: { color: p.textSecondary },
      axisLine: { lineStyle: { color: p.border } }
    },
    yAxis: [
      {
        type: 'value',
        name: '订单数',
        minInterval: 1,
        nameTextStyle: { color: p.textSecondary },
        axisLabel: { color: p.textSecondary },
        splitLine: { lineStyle: { color: p.border } }
      },
      {
        type: 'value',
        name: '销售额（元）',
        nameTextStyle: { color: p.textSecondary },
        axisLabel: { color: p.textSecondary },
        splitLine: { show: false }
      }
    ],
    series: [
      {
        name: '订单数',
        type: 'bar',
        data: props.data.map((d) => d.orderCount),
        barMaxWidth: 28,
        itemStyle: { borderRadius: [4, 4, 0, 0] }
      },
      {
        name: '销售额',
        type: 'line',
        yAxisIndex: 1,
        data: props.data.map((d) => d.amount),
        smooth: true,
        symbolSize: 7,
        lineStyle: { width: 2.5 }
      }
    ]
  }
}

const { chartRef, render } = useChart(buildOption)
watch(() => props.data, () => requestAnimationFrame(render), { deep: true })
</script>

<style scoped lang="scss" src="../styles/TrendChart.scss"></style>
