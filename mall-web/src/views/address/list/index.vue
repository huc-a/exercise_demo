<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import ErrorState from '@/components/ErrorState.vue'
import AddressCard from './widgets/AddressCard.vue'
import AddressFormDialog from './widgets/AddressFormDialog.vue'
import { deleteAddress, fetchAddresses, setDefaultAddress } from './services'
import { isRequestCanceled } from '@/services/http'
import type { Address } from '@/types'

const addresses = ref<Address[]>([])
const loading = ref(false)
const loadError = ref(false)
const actingId = ref<number | null>(null)
const actingAction = ref<'default' | 'delete' | null>(null)
const dialogOpen = ref(false)
const editing = ref<Address | null>(null)
let controller: AbortController | null = null

async function loadAddresses(): Promise<void> {
  controller?.abort()
  const current = new AbortController()
  controller = current
  loading.value = true
  loadError.value = false
  try {
    addresses.value = await fetchAddresses(current.signal)
  } catch (error) {
    if (isRequestCanceled(error)) return
    addresses.value = []
    loadError.value = true
  } finally {
    if (controller === current) loading.value = false
  }
}

function openCreate(): void {
  editing.value = null
  dialogOpen.value = true
}

function openEdit(address: Address): void {
  editing.value = address
  dialogOpen.value = true
}

async function handleSetDefault(address: Address): Promise<void> {
  if (actingId.value !== null) return
  actingId.value = address.id
  actingAction.value = 'default'
  try {
    await setDefaultAddress(address.id)
    ElMessage.success('已设为默认地址')
    await loadAddresses()
  } catch {
    // 错误已由拦截器提示
  } finally {
    actingId.value = null
    actingAction.value = null
  }
}

async function handleRemove(address: Address): Promise<void> {
  if (actingId.value !== null) return
  try {
    await ElMessageBox.confirm(
      `确定要删除${address.receiverName}的收货地址吗？删除后不可恢复。`,
      '删除地址',
      {
        confirmButtonText: '确定删除',
        cancelButtonText: '再想想',
        type: 'warning',
        closeOnClickModal: false
      }
    )
  } catch {
    return
  }
  actingId.value = address.id
  actingAction.value = 'delete'
  try {
    await deleteAddress(address.id)
    ElMessage.success('地址已删除')
    await loadAddresses()
  } catch {
    // 错误已由拦截器提示
  } finally {
    actingId.value = null
    actingAction.value = null
  }
}

onMounted(() => { void loadAddresses() })
onBeforeUnmount(() => controller?.abort())
</script>

<template>
  <div>
    <div class="page-head">
      <h1 class="page-title">收货地址</h1>
      <el-button type="primary" :icon="Plus" @click="openCreate">新增地址</el-button>
    </div>

    <div v-if="loading && addresses.length === 0" class="grid" aria-busy="true" aria-hidden="true">
      <el-card v-for="n in 4" :key="n" shadow="never">
        <el-skeleton :rows="3" animated />
      </el-card>
    </div>

    <ErrorState v-else-if="loadError" @retry="loadAddresses" />

    <div v-else v-loading="loading" :aria-busy="loading">
      <el-empty v-if="!loading && addresses.length === 0" description="还没有收货地址">
        <el-button type="primary" :icon="Plus" @click="openCreate">新增地址</el-button>
      </el-empty>

      <div v-else class="grid">
        <AddressCard
          v-for="address in addresses"
          :key="address.id"
          :address="address"
          :acting="actingId === address.id ? actingAction : null"
          @edit="openEdit"
          @remove="handleRemove"
          @set-default="handleSetDefault"
        />
      </div>
    </div>

    <AddressFormDialog v-model="dialogOpen" :address="editing" @saved="loadAddresses" />
  </div>
</template>

<style scoped lang="scss" src="./styles/index.scss"></style>
