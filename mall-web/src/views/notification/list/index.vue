<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { Bell, Refresh } from '@element-plus/icons-vue'
import ErrorState from '@/components/ErrorState.vue'
import { fetchNotifications } from './services'
import { isRequestCanceled } from '@/services/http'
import { formatPrice, formatTime } from '@/utils/format'
import type { NotificationItem } from '@/types'

const notifications = ref<NotificationItem[]>([])
const loading = ref(false)
const loadError = ref(false)
let controller: AbortController | null = null

async function loadNotifications(): Promise<void> {
  controller?.abort()
  const current = new AbortController()
  controller = current
  loading.value = true
  loadError.value = false
  try {
    notifications.value = await fetchNotifications(current.signal)
  } catch (error) {
    if (isRequestCanceled(error)) return
    notifications.value = []
    loadError.value = true
  } finally {
    if (controller === current) loading.value = false
  }
}

onMounted(() => { void loadNotifications() })
onBeforeUnmount(() => controller?.abort())
</script>

<template>
  <div>
    <div class="page-head">
      <h1 class="page-title">通知</h1>
      <el-button
        text
        :icon="Refresh"
        :loading="loading"
        :disabled="loading"
        @click="loadNotifications"
      >
        刷新
      </el-button>
    </div>

    <div v-if="loading && notifications.length === 0" aria-busy="true" aria-hidden="true">
      <el-card v-for="n in 3" :key="n" shadow="never" class="notice-card">
        <el-skeleton :rows="2" animated />
      </el-card>
    </div>

    <ErrorState v-else-if="loadError" @retry="loadNotifications" />

    <div v-else v-loading="loading" :aria-busy="loading">
      <el-empty v-if="!loading && notifications.length === 0" description="暂无通知" />

      <ul class="notice-list">
        <li v-for="(item, index) in notifications" :key="index">
          <el-card shadow="never" class="notice-card">
          <div class="notice">
            <el-icon class="notice-icon" aria-hidden="true"><Bell /></el-icon>
            <div class="notice-body">
            <template v-if="item.data">
              <h2 class="notice-title">{{ item.data.title || '订单通知' }}</h2>
              <div class="notice-text">
                <span v-if="item.data.orderNo">订单号 {{ item.data.orderNo }}</span>
                <span v-else-if="item.data.orderId">订单 {{ item.data.orderId }}</span>
                <span v-if="item.data.totalAmount != null">
                  ，金额 {{ formatPrice(item.data.totalAmount) }}
                </span>
                <span v-else-if="item.data.money != null">
                  ，金额 {{ formatPrice(item.data.money) }}
                </span>
                <span v-if="item.data.message">。{{ item.data.message }}</span>
              </div>
              <div v-if="item.data.createTime || item.data.time" class="notice-time">
                {{ formatTime(item.data.createTime || item.data.time) }}
              </div>
            </template>
            <div v-else class="notice-text">{{ item.raw }}</div>
          </div>
        </div>
          </el-card>
        </li>
      </ul>
    </div>
  </div>
</template>

<style scoped lang="scss" src="./styles/index.scss"></style>
