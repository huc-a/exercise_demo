import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type { Ref } from 'vue'
import * as echarts from 'echarts/core'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import type { EChartsOption } from 'echarts'
import { useTheme } from '@/composables/useTheme'

echarts.use([
  LineChart,
  BarChart,
  PieChart,
  GridComponent,
  TooltipComponent,
  LegendComponent,
  CanvasRenderer
])

/** 读取 Design Token 当前值（双主题下图表配色跟随切换） */
export function tokenColor(name: string): string {
  return getComputedStyle(document.documentElement).getPropertyValue(name).trim()
}

export interface ChartPalette {
  primary: string
  success: string
  warning: string
  danger: string
  info: string
  textPrimary: string
  textSecondary: string
  border: string
  surface: string
}

export function chartPalette(): ChartPalette {
  return {
    primary: tokenColor('--color-primary'),
    success: tokenColor('--color-success'),
    warning: tokenColor('--color-warning'),
    danger: tokenColor('--color-danger'),
    info: tokenColor('--color-info'),
    textPrimary: tokenColor('--text-primary'),
    textSecondary: tokenColor('--text-secondary'),
    border: tokenColor('--border-color-light'),
    surface: tokenColor('--bg-surface-raised')
  }
}

/**
 * ECharts 生命周期封装：挂载初始化、数据/主题变化重绘、
 * 容器尺寸变化 resize、卸载 dispose，避免内存泄漏。
 */
export function useChart(buildOption: (palette: ChartPalette) => EChartsOption): {
  chartRef: Ref<HTMLDivElement | undefined>
  render: () => void
} {
  const chartRef = ref<HTMLDivElement>()
  const { theme } = useTheme()
  let chart: echarts.ECharts | undefined
  let observer: ResizeObserver | undefined

  function render(): void {
    if (!chartRef.value) return
    // 骨架/空状态切换会换 DOM 节点，旧实例绑在已卸载节点上需重建
    if (chart && chart.getDom() !== chartRef.value) {
      chart.dispose()
      chart = undefined
    }
    if (!chart) chart = echarts.init(chartRef.value)
    chart.setOption(buildOption(chartPalette()), { notMerge: true })
  }

  onMounted(() => {
    render()
    if (chartRef.value && typeof ResizeObserver !== 'undefined') {
      observer = new ResizeObserver(() => chart?.resize())
      observer.observe(chartRef.value)
    }
  })

  // 主题切换后 Token 值已变，下一帧重绘保证读到新配色
  watch(theme, () => requestAnimationFrame(render))

  onBeforeUnmount(() => {
    observer?.disconnect()
    chart?.dispose()
    chart = undefined
  })

  return { chartRef, render }
}
