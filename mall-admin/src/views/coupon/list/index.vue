<template>
  <el-card shadow="never" class="coupon-page">
    <div class="page-toolbar">
      <el-input
        v-model="keyword"
        placeholder="按优惠券名称搜索"
        clearable
        class="coupon-page__search"
        aria-label="按优惠券名称搜索"
        :prefix-icon="Search"
        @keyup.enter="handleSearch"
      />
      <el-button :icon="Search" :loading="loading" @click="handleSearch">搜索</el-button>
      <span class="page-toolbar__spacer" />
      <el-button type="primary" :icon="Plus" @click="dialogRef?.openCreate()">新增优惠券</el-button>
    </div>

    <div v-if="loadError && records.length === 0 && !loading" class="load-error" role="alert">
      <p>优惠券列表加载失败，请检查网络后重试。</p>
      <el-button type="primary" :icon="Refresh" :loading="loading" @click="loadData">重新加载</el-button>
    </div>
    <CouponTable
      v-else
      :records="records"
      :loading="loading"
      :deleting-id="deletingId"
      :empty-text="keyword ? '未找到匹配的优惠券' : '暂无商品，点击「新增优惠券」添加'"
      @edit="(row) => dialogRef?.openEdit(row)"
      @delete="handleDelete"
    />

    <nav aria-label="优惠券列表分页">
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

    <CouponFormDialog ref="dialogRef" @saved="loadData" />
  </el-card>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import CouponTable from './widgets/CouponTable.vue'
import CouponFormDialog from './widgets/CouponFormDialog.vue'
import { deleteCoupon, getCoupons } from './services'
import { debounce } from '@/utils/debounce'
import type { Coupon } from '@/types'

const loading = ref<boolean>(false)
const loadError = ref<boolean>(false)
const records = ref<Coupon[]>([])
const total = ref<number>(0)
const page = ref<number>(1)
const size = ref<number>(10)
const keyword = ref<string>('')
const deletingId = ref<number | null>(null)
const dialogRef = ref<InstanceType<typeof CouponFormDialog>>()

let requestSeq = 0

async function loadData(): Promise<void> {
  const seq = ++requestSeq
  loading.value = true
  try {
    const data = await getCoupons({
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

async function handleDelete(row: Coupon): Promise<void> {
  if (deletingId.value !== null) return
  try {
    await ElMessageBox.confirm(`确定要删除优惠券「${row.name}」吗？删除后不可恢复。`, '删除确认', {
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
    await deleteCoupon(row.id)
    ElMessage.success('优惠券已删除')
    // 当前页删空了就回退一页
    if (records.value.length === 1 && page.value > 1) page.value -= 1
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
