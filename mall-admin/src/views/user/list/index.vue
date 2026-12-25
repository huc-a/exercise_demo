<template>
  <el-card shadow="never" class="user-page">
    <div class="page-toolbar">
      <el-input
        v-model="keyword"
        placeholder="按用户名 / 昵称搜索"
        clearable
        class="user-page__search"
        aria-label="按用户名或昵称搜索"
        :prefix-icon="Search"
        @keyup.enter="handleSearch"
      />
      <el-button :icon="Search" :loading="loading" @click="handleSearch">搜索</el-button>
      <span class="page-toolbar__spacer" />
      <el-button :icon="Refresh" :loading="loading" @click="loadData">刷新</el-button>
    </div>

    <div v-if="loadError && records.length === 0 && !loading" class="load-error" role="alert">
      <p>用户列表加载失败，请检查网络后重试。</p>
      <el-button type="primary" :icon="Refresh" :loading="loading" @click="loadData">
        重新加载
      </el-button>
    </div>
    <UserTable
      v-else
      :records="records"
      :loading="loading"
      :toggling-id="togglingId"
      :empty-text="keyword ? '未找到匹配的用户' : '暂无用户'"
      @toggle="handleToggle"
    />

    <nav aria-label="用户列表分页">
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
  </el-card>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import UserTable from './widgets/UserTable.vue'
import { getUsers, updateUserStatus } from './services'
import { debounce } from '@/utils/debounce'
import type { AdminUser, UserStatus } from '@/types'

const loading = ref<boolean>(false)
const loadError = ref<boolean>(false)
const records = ref<AdminUser[]>([])
const total = ref<number>(0)
const page = ref<number>(1)
const size = ref<number>(10)
const keyword = ref<string>('')
const togglingId = ref<number | null>(null)

let requestSeq = 0

async function loadData(): Promise<void> {
  const seq = ++requestSeq
  loading.value = true
  try {
    const data = await getUsers({
      page: page.value,
      size: size.value,
      keyword: keyword.value.trim() || undefined
    })
    if (seq !== requestSeq) return
    records.value = data.records ?? []
    total.value = data.total ?? 0
    loadError.value = false
  } catch {
    if (seq === requestSeq) loadError.value = true
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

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

async function handleToggle(row: AdminUser): Promise<void> {
  if (togglingId.value !== null || row.role === 'ADMIN') return
  const nextStatus: UserStatus = row.status === 1 ? 0 : 1
  const action = nextStatus === 0 ? '禁用' : '启用'
  try {
    await ElMessageBox.confirm(
      nextStatus === 0
        ? `确定要禁用用户「${row.username}」吗？禁用后该用户将无法登录。`
        : `确定要启用用户「${row.username}」吗？`,
      `${action}确认`,
      {
        type: 'warning',
        confirmButtonText: action,
        cancelButtonText: '取消',
        confirmButtonClass: nextStatus === 0 ? 'el-button--danger' : undefined
      }
    )
  } catch {
    return
  }
  togglingId.value = row.id
  try {
    await updateUserStatus(row.id, nextStatus)
    ElMessage.success(`用户已${action}`)
    await loadData()
  } catch {
    // 错误提示已由拦截器弹出
  } finally {
    togglingId.value = null
  }
}

onMounted(loadData)
</script>

<style scoped lang="scss" src="./styles/index.scss"></style>
