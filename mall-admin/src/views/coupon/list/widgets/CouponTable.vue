<template>
  <div class="table-wrap table-wrap--wide" :aria-busy="loading">
    <el-table v-loading="loading" :data="records" border stripe row-key="id">
      <template #empty>
        <el-empty :description="emptyText" :image-size="80" />
      </template>
      <el-table-column label="ID" width="70" align="center">
        <template #default="{ row }: { row: Coupon }">
          <span class="num">{{ row.id }}</span>
        </template>
      </el-table-column>
      <el-table-column label="名称" min-width="180">
        <template #default="{ row }: { row: Coupon }">
          <span class="coupon-table__name ellipsis" :title="row.name">{{ row.name }}</span>
        </template>
      </el-table-column>
      <el-table-column label="类型" width="100" align="center">
        <template #default="{ row }: { row: Coupon }">
          <el-tag :type="row.type === 'DISCOUNT' ? 'warning' : 'primary'">
            {{ COUPON_TYPE_MAP[row.type]?.text ?? row.type }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="优惠" min-width="170">
        <template #default="{ row }: { row: Coupon }">
          <span class="num">满 ¥{{ formatMoney(row.threshold) }}</span>
          <span class="coupon-table__value">{{ couponValueText(row.type, row.discountValue) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="领取进度" min-width="180">
        <template #default="{ row }: { row: Coupon }">
          <el-progress
            :percentage="claimPercent(row)"
            :stroke-width="8"
            :aria-label="`已领取 ${row.claimedCount} / ${row.totalCount}`"
          />
          <span class="text-secondary num">{{ row.claimedCount }} / {{ row.totalCount }} 张</span>
        </template>
      </el-table-column>
      <el-table-column label="有效期" min-width="200">
        <template #default="{ row }: { row: Coupon }">
          <div class="num">{{ formatTime(row.startTime) }}</div>
          <div class="text-secondary num">至 {{ formatTime(row.endTime) }}</div>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }: { row: Coupon }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="160" align="center" fixed="right">
        <template #default="{ row }: { row: Coupon }">
          <el-button
            type="primary"
            link
            :icon="Edit"
            :disabled="deletingId !== null"
            :aria-label="`编辑优惠券 ${row.name}`"
            @click="emit('edit', row)"
          >
            编辑
          </el-button>
          <el-button
            type="danger"
            link
            :icon="Delete"
            :loading="deletingId === row.id"
            :disabled="deletingId !== null && deletingId !== row.id"
            :aria-label="`删除优惠券 ${row.name}`"
            @click="emit('delete', row)"
          >
            删除
          </el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { Delete, Edit } from '@element-plus/icons-vue'
import { COUPON_TYPE_MAP, couponValueText } from '../constants'
import { formatMoney, formatTime } from '@/utils/format'
import type { Coupon } from '@/types'

defineProps<{
  records: Coupon[]
  loading: boolean
  deletingId: number | null
  emptyText: string
}>()

const emit = defineEmits<{ edit: [row: Coupon]; delete: [row: Coupon] }>()

function claimPercent(row: Coupon): number {
  if (!row.totalCount || row.totalCount <= 0) return 0
  return Math.min(100, Math.round((row.claimedCount / row.totalCount) * 100))
}
</script>

<style scoped lang="scss" src="../styles/CouponTable.scss"></style>
