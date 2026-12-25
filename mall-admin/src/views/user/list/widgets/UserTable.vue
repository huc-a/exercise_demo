<template>
  <div class="table-wrap table-wrap--wide" :aria-busy="loading">
    <el-table v-loading="loading" :data="records" border stripe row-key="id">
      <template #empty>
        <el-empty :description="emptyText" :image-size="80" />
      </template>
      <el-table-column label="ID" width="80" align="center">
        <template #default="{ row }: { row: AdminUser }">
          <span class="num">{{ row.id }}</span>
        </template>
      </el-table-column>
      <el-table-column label="用户名" min-width="170">
        <template #default="{ row }: { row: AdminUser }">
          <span class="user-table__name ellipsis" :title="row.username">{{ row.username }}</span>
        </template>
      </el-table-column>
      <el-table-column label="昵称" min-width="150">
        <template #default="{ row }: { row: AdminUser }">
          <span class="ellipsis" :title="row.nickname ?? ''">{{ row.nickname || '—' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="角色" width="110" align="center">
        <template #default="{ row }: { row: AdminUser }">
          <el-tag :type="row.role === 'ADMIN' ? 'danger' : 'info'">
            {{ row.role === 'ADMIN' ? '管理员' : '普通用户' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="110" align="center">
        <template #default="{ row }: { row: AdminUser }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '正常' : '已禁用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="注册时间" width="180">
        <template #default="{ row }: { row: AdminUser }">
          <span class="num">{{ formatTime(row.createTime) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="130" align="center" fixed="right">
        <template #default="{ row }: { row: AdminUser }">
          <el-button
            v-if="row.role !== 'ADMIN'"
            :type="row.status === 1 ? 'danger' : 'success'"
            link
            :loading="togglingId === row.id"
            :disabled="togglingId !== null && togglingId !== row.id"
            :aria-label="`${row.status === 1 ? '禁用' : '启用'}用户 ${row.username}`"
            @click="emit('toggle', row)"
          >
            {{ row.status === 1 ? '禁用' : '启用' }}
          </el-button>
          <span v-else class="text-secondary" aria-label="管理员不可禁用">—</span>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { formatTime } from '@/utils/format'
import type { AdminUser } from '@/types'

defineProps<{
  records: AdminUser[]
  loading: boolean
  togglingId: number | null
  emptyText: string
}>()

const emit = defineEmits<{ toggle: [row: AdminUser] }>()
</script>

<style scoped lang="scss" src="../styles/UserTable.scss"></style>
