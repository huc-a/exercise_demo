<template>
  <div class="table-wrap table-wrap--wide" :aria-busy="loading">
    <el-table v-loading="loading" :data="records" border stripe row-key="id">
      <template #empty>
        <el-empty :description="emptyText" :image-size="80" />
      </template>
      <el-table-column label="ID" width="70" align="center">
        <template #default="{ row }: { row: Review }">
          <span class="num">{{ row.id }}</span>
        </template>
      </el-table-column>
      <el-table-column label="商品" min-width="180">
        <template #default="{ row }: { row: Review }">
          <span class="review-table__name ellipsis" :title="productLabel(row)">
            {{ productLabel(row) }}
          </span>
        </template>
      </el-table-column>
      <el-table-column label="用户" min-width="140">
        <template #default="{ row }: { row: Review }">
          <span class="ellipsis" :title="userLabel(row)">{{ userLabel(row) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="评分" width="170" align="center">
        <template #default="{ row }: { row: Review }">
          <el-rate
            :model-value="row.rating"
            disabled
            show-score
            score-template="{value} 分"
            :aria-label="`评分 ${row.rating} 分（满分 5 分）`"
          />
        </template>
      </el-table-column>
      <el-table-column label="评价内容" min-width="260">
        <template #default="{ row }: { row: Review }">
          <p class="review-table__content">{{ row.content }}</p>
        </template>
      </el-table-column>
      <el-table-column label="评价时间" width="180">
        <template #default="{ row }: { row: Review }">
          <span class="num">{{ formatTime(row.createTime) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="110" align="center" fixed="right">
        <template #default="{ row }: { row: Review }">
          <el-button
            type="danger"
            link
            :icon="Delete"
            :loading="deletingId === row.id"
            :disabled="deletingId !== null && deletingId !== row.id"
            :aria-label="`删除评价 ${row.id}`"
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
import { Delete } from '@element-plus/icons-vue'
import { formatTime } from '@/utils/format'
import type { Review } from '@/types'

defineProps<{
  records: Review[]
  loading: boolean
  deletingId: number | null
  emptyText: string
}>()

const emit = defineEmits<{ delete: [row: Review] }>()

function productLabel(row: Review): string {
  return row.productName || `商品 #${row.productId}`
}

function userLabel(row: Review): string {
  return row.nickname || row.username || `用户 #${row.userId}`
}
</script>

<style scoped lang="scss" src="../styles/ReviewTable.scss"></style>
