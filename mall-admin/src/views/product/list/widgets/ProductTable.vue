<template>
  <div class="table-wrap table-wrap--wide" :aria-busy="loading">
    <el-table v-loading="loading" :data="records" border stripe>
      <template #empty>
        <el-empty :description="emptyText" :image-size="80" />
      </template>
      <el-table-column label="图片" width="88" align="center">
        <template #default="{ row }: { row: Product }">
          <ProductThumb :src="row.imageUrl" :alt="row.name" preview />
        </template>
      </el-table-column>
      <el-table-column label="ID" width="70" align="center">
        <template #default="{ row }: { row: Product }">
          <span class="num">{{ row.id }}</span>
        </template>
      </el-table-column>
      <el-table-column label="名称" min-width="220">
        <template #default="{ row }: { row: Product }">
          <div class="product-table__name ellipsis" :title="row.name">{{ row.name }}</div>
          <div v-if="row.subtitle" class="text-secondary ellipsis" :title="row.subtitle">
            {{ row.subtitle }}
          </div>
        </template>
      </el-table-column>
      <el-table-column label="分类" width="130" show-overflow-tooltip>
        <template #default="{ row }: { row: Product }">{{ row.categoryName || '—' }}</template>
      </el-table-column>
      <el-table-column label="价格" width="120" align="right" header-align="right">
        <template #default="{ row }: { row: Product }">
          <span class="num">¥{{ formatMoney(row.price) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="库存" width="90" align="center">
        <template #default="{ row }: { row: Product }">
          <span class="num" :class="{ 'product-table__stock-low': row.stock <= 0 }">
            {{ row.stock }}
          </span>
        </template>
      </el-table-column>
      <el-table-column label="销量" width="90" align="center">
        <template #default="{ row }: { row: Product }">
          <span class="num">{{ row.sales ?? 0 }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }: { row: Product }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '已上架' : '已下架' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="160" align="center" fixed="right">
        <template #default="{ row }: { row: Product }">
          <el-button
            type="primary"
            link
            :icon="Edit"
            :disabled="deletingId !== null"
            :aria-label="`编辑商品 ${row.name}`"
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
            :aria-label="`删除商品 ${row.name}`"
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
import ProductThumb from '@/components/ProductThumb.vue'
import { formatMoney } from '@/utils/format'
import type { Product } from '@/types'

defineProps<{
  records: Product[]
  loading: boolean
  deletingId: number | null
  emptyText: string
}>()

const emit = defineEmits<{ edit: [row: Product]; delete: [row: Product] }>()
</script>

<style scoped lang="scss" src="../styles/ProductTable.scss"></style>
