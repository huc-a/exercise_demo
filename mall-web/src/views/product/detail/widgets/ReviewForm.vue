<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { createReview } from '../services'
import { isLoggedIn } from '@/stores/session'

// 发表评价：登录后星级 + 内容校验提交；未登录显示登录引导（带回跳）。
const props = defineProps<{ productId: number }>()
const emit = defineEmits<{ submitted: [] }>()

const route = useRoute()
const router = useRouter()
const rating = ref(0)
const content = ref('')
const ratingError = ref('')
const contentError = ref('')
const submitting = ref(false)

const MAX_LENGTH = 500

function goLogin(): void {
  void router.push({ path: '/login', query: { redirect: route.fullPath } })
}

async function submit(): Promise<void> {
  if (submitting.value) return
  ratingError.value = rating.value >= 1 ? '' : '请先选择星级'
  const text = content.value.trim()
  contentError.value = text === '' ? '请填写评价内容' : ''
  if (ratingError.value || contentError.value) return
  submitting.value = true
  try {
    await createReview(props.productId, { rating: rating.value, content: text })
    rating.value = 0
    content.value = ''
    ElMessage.success({ message: '评价发表成功', grouping: true, duration: 2000 })
    emit('submitted')
  } catch {
    // 失败保留已填内容，错误提示由 http 拦截器统一 toast
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="review-form">
    <template v-if="isLoggedIn">
      <h3 class="form-title">发表评价</h3>
      <div class="form-row">
        <span class="form-label" id="review-rating-label">评分</span>
        <el-rate
          v-model="rating"
          class="form-rate"
          aria-labelledby="review-rating-label"
          @change="ratingError = ''"
        />
        <span v-if="rating > 0" class="form-rating-text">{{ rating }} 分</span>
      </div>
      <p v-if="ratingError" class="form-error" role="alert">{{ ratingError }}</p>
      <label class="visually-hidden" for="review-content">评价内容</label>
      <el-input
        id="review-content"
        v-model="content"
        type="textarea"
        :rows="3"
        :maxlength="MAX_LENGTH"
        show-word-limit
        placeholder="说说这件商品怎么样…"
        @input="contentError = ''"
      />
      <p v-if="contentError" class="form-error" role="alert">{{ contentError }}</p>
      <div class="form-actions">
        <el-button type="primary" :loading="submitting" @click="submit">
          提交评价
        </el-button>
      </div>
    </template>
    <p v-else class="login-guide">
      登录后可以发表评价
      <el-button type="primary" link @click="goLogin">去登录</el-button>
    </p>
  </div>
</template>

<style scoped lang="scss" src="../styles/ReviewForm.scss"></style>
