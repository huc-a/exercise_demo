<template>
  <el-card shadow="never" class="product-page">
    <div class="page-toolbar">
      <el-input
        v-model="keyword"
        placeholder="按商品名称搜索"
        clearable
        class="product-page__search"
        aria-label="按商品名称搜索"
        :prefix-icon="Search"
        @keyup.enter="handleSearch"
      />
      <el-button :icon="Search" :loading="loading" @click="handleSearch">搜索</el-button>
      <span class="page-toolbar__spacer" />
      <el-button type="primary" :icon="Plus" @click="dialogRef?.openCreate()">新增商品</el-button>
    </div>

    <div v-if="loadError && records.length === 0 && !loading" class="load-error" role="alert">
      <p>商品列表加载失败，请检查网络后重试。</p>
      <el-button type="primary" :icon="Refresh" :loading="loading" @click="loadData">重新加载</el-button>
    </div>
    <ProductTable
      v-else
      :records="records"
      :loading="loading"
      :deleting-id="deletingId"
      :empty-text="keyword ? '未找到匹配的商品' : '暂无商品，点击「新增商品」添加'"
      @edit="(row) => dialogRef?.openEdit(row)"
      @delete="handleDelete"
    />

    <nav aria-label="商品列表分页">
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="size"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next, jumper"
        class="page-pagination"
        @current-change="loadData"
        @size-change="handleSizeChange"
      />
    </nav>

    <ProductFormDialog ref="dialogRef" :categories="categories" @saved="loadData" />
  </el-card>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import ProductTable from './widgets/ProductTable.vue'
import ProductFormDialog from './widgets/ProductFormDialog.vue'
import { deleteProduct, getCategories, getProducts } from './services'
import { debounce } from '@/utils/debounce'
import type { Category, Product } from '@/types'

const loading = ref<boolean>(false)
const loadError = ref<boolean>(false)
const records = ref<Product[]>([])
const categories = ref<Category[]>([])
const total = ref<number>(0)
const page = ref<number>(1)
const size = ref<number>(10)
const keyword = ref<string>('')
const deletingId = ref<number | null>(null)
const dialogRef = ref<InstanceType<typeof ProductFormDialog>>()

let requestSeq = 0

async function loadData(): Promise<void> {
  const seq = ++requestSeq
  loading.value = true
  try {
    const data = await getProducts({
      page: page.value,
      size: size.value,
      keyword: keyword.value.trim() || undefined
    })
    if (seq !== requestSeq) return // 旧请求后到不覆盖新结果（防搜索竞态）
    records.value = data.records ?? []
    total.value = data.total ?? 0
    loadError.value = false
  } catch {
    if (seq === requestSeq) loadError.value = true
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

async function loadCategories(): Promise<void> {
  try {
    categories.value = (await getCategories()) ?? []
  } catch {
    categories.value = []
  }
}

/* 搜索防抖：输入停顿 400ms 自动查；回车/按钮立即查并取消待触发的防抖 */
const debouncedSearch = debounce((): void => {
  page.value = 1
  void loadData()
}, 400)

watch(keyword, () => debouncedSearch())
onBeforeUnmount(() => debouncedSearch.cancel())

function handleSearch(): void {
  debouncedSearch.cancel()
  page.value = 1
  void loadData()
}

function handleSizeChange(): void {
  page.value = 1
  void loadData()
}

async function handleDelete(row: Product): Promise<void> {
  if (deletingId.value !== null) return
  try {
    await ElMessageBox.confirm(`确定要删除商品「${row.name}」吗？删除后不可恢复。`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      confirmButtonClass: 'el-button--danger'
    })
  } catch {
    return
  }
  deletingId.value = row.id
  try {
    await deleteProduct(row.id)
    ElMessage.success('商品已删除')
    // 当前页删空了就回退一页
    if (records.value.length === 1 && page.value > 1) page.value -= 1
    await loadData()
  } catch {
    // 错误提示已由拦截器弹出
  } finally {
    deletingId.value = null
  }
}

onMounted(() => {
  void loadCategories()
  void loadData()
})
</script>

<style scoped lang="scss" src="./styles/index.scss"></style>
