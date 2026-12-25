<template>
  <el-card shadow="never" class="category-page">
    <div class="page-toolbar">
      <el-button type="primary" :icon="Plus" @click="dialogRef?.openCreate(categories.length)">
        新增分类
      </el-button>
      <span class="page-toolbar__spacer" />
      <span class="category-page__count num">共 {{ categories.length }} 个分类</span>
      <el-button :icon="Refresh" :loading="loading" @click="loadData">刷新</el-button>
    </div>

    <div v-if="loadError && categories.length === 0 && !loading" class="load-error" role="alert">
      <p>分类列表加载失败，请检查网络后重试。</p>
      <el-button type="primary" :icon="Refresh" :loading="loading" @click="loadData">重新加载</el-button>
    </div>
    <div v-else class="table-wrap table-wrap--narrow" :aria-busy="loading">
      <el-table v-loading="loading" :data="categories" border stripe>
        <template #empty>
          <el-empty description="暂无分类，点击「新增分类」添加" :image-size="80" />
        </template>
        <el-table-column label="ID" width="90" align="center">
          <template #default="{ row }: { row: Category }">
            <span class="num">{{ row.id }}</span>
          </template>
        </el-table-column>
        <el-table-column label="分类名称" min-width="220">
          <template #default="{ row }: { row: Category }">
            <span class="ellipsis category-page__name" :title="row.name">{{ row.name }}</span>
          </template>
        </el-table-column>
        <el-table-column label="排序" width="110" align="center">
          <template #default="{ row }: { row: Category }">
            <span class="num">{{ row.sort }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" align="center" fixed="right">
          <template #default="{ row }: { row: Category }">
            <el-button
              type="primary"
              link
              :icon="Edit"
              :disabled="deletingId !== null"
              :aria-label="`编辑分类 ${row.name}`"
              @click="dialogRef?.openEdit(row)"
            >
              编辑
            </el-button>
            <el-button
              type="danger"
              link
              :icon="Delete"
              :loading="deletingId === row.id"
              :disabled="deletingId !== null && deletingId !== row.id"
              :aria-label="`删除分类 ${row.name}`"
              @click="handleDelete(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <CategoryFormDialog ref="dialogRef" @saved="loadData" />
  </el-card>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Edit, Plus, Refresh } from '@element-plus/icons-vue'
import CategoryFormDialog from './widgets/CategoryFormDialog.vue'
import { deleteCategory, getCategories } from './services'
import type { Category } from '@/types'

const loading = ref<boolean>(false)
const loadError = ref<boolean>(false)
const categories = ref<Category[]>([])
const deletingId = ref<number | null>(null)
const dialogRef = ref<InstanceType<typeof CategoryFormDialog>>()

async function loadData(): Promise<void> {
  if (loading.value) return
  loading.value = true
  try {
    const data = (await getCategories()) ?? []
    // 按 sort 升序展示，和前台顺序一致
    categories.value = [...data].sort((a, b) => (a.sort ?? 0) - (b.sort ?? 0))
    loadError.value = false
  } catch {
    loadError.value = true
  } finally {
    loading.value = false
  }
}

async function handleDelete(row: Category): Promise<void> {
  if (deletingId.value !== null) return
  try {
    await ElMessageBox.confirm(
      `确定要删除分类「${row.name}」吗？该分类下如有商品可能删除失败。`,
      '删除确认',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消', confirmButtonClass: 'el-button--danger' }
    )
  } catch {
    return
  }
  deletingId.value = row.id
  try {
    await deleteCategory(row.id)
    ElMessage.success('分类已删除')
    await loadData()
  } catch {
    // 错误提示已由拦截器弹出
  } finally {
    deletingId.value = null
  }
}

onMounted(loadData)
</script>

<style scoped lang="scss" src="./styles/index.scss"></style>
