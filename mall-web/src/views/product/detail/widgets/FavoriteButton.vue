<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Star, StarFilled } from '@element-plus/icons-vue'
import { addFavorite, fetchFavoriteStatus, removeFavorite } from '../services'
import { isRequestCanceled } from '@/services/http'
import { isLoggedIn } from '@/stores/session'

// 收藏按钮：登录才查状态；未登录点击跳登录并带回跳；
// 切换乐观更新 + 防重复，失败回滚（错误提示由 http 拦截器统一 toast）。
const props = defineProps<{ productId: number }>()

const route = useRoute()
const router = useRouter()
const favorited = ref(false)
const checking = ref(false)
const toggling = ref(false)
let controller: AbortController | null = null
let requestSeq = 0

async function checkStatus(): Promise<void> {
  if (!isLoggedIn.value) {
    favorited.value = false
    return
  }
  controller?.abort()
  const current = new AbortController()
  controller = current
  const seq = ++requestSeq
  checking.value = true
  try {
    const data = await fetchFavoriteStatus(props.productId, current.signal)
    if (seq !== requestSeq) return
    favorited.value = data?.favorited === true
  } catch (error) {
    if (seq !== requestSeq || isRequestCanceled(error)) return
    // 查状态失败保持未收藏态，点击时仍可尝试收藏
    favorited.value = false
  } finally {
    if (seq === requestSeq) checking.value = false
  }
}

async function toggle(): Promise<void> {
  if (toggling.value) return
  if (!isLoggedIn.value) {
    void router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  const previous = favorited.value
  favorited.value = !previous
  toggling.value = true
  try {
    if (previous) await removeFavorite(props.productId)
    else await addFavorite(props.productId)
    ElMessage.success({
      message: previous ? '已取消收藏' : '已加入收藏',
      grouping: true,
      duration: 2000
    })
  } catch {
    favorited.value = previous
  } finally {
    toggling.value = false
  }
}

onMounted(() => { void checkStatus() })
// 商品切换（同页跳另一商品）或登录态变化时重查
watch(() => props.productId, () => { void checkStatus() })
watch(isLoggedIn, () => { void checkStatus() })
onBeforeUnmount(() => controller?.abort())
</script>

<template>
  <el-button
    size="large"
    class="favorite-btn"
    :class="{ 'favorite-btn--active': favorited }"
    :icon="favorited ? StarFilled : Star"
    :loading="checking || toggling"
    :aria-pressed="favorited"
    :aria-label="favorited ? '取消收藏该商品' : '收藏该商品'"
    @click="toggle"
  >
    {{ favorited ? '已收藏' : '收藏' }}
  </el-button>
</template>

<style scoped lang="scss" src="../styles/FavoriteButton.scss"></style>
