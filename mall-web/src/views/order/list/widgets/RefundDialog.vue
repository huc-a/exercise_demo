<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { refundOrder } from '../services'
import { formatPrice } from '@/utils/format'
import type { Order } from '@/types'

const props = defineProps<{ modelValue: boolean; order: Order }>()
const emit = defineEmits<{ 'update:modelValue': [visible: boolean]; success: [] }>()

const formRef = ref<FormInstance | null>(null)
const submitting = ref(false)
const form = reactive({ reason: '' })

const rules: FormRules = {
  reason: [
    { required: true, message: '请填写退款原因', trigger: 'blur' },
    { max: 200, message: '退款原因最多 200 字', trigger: 'blur' }
  ]
}

// 每次打开清空上次填写与校验状态
watch(
  () => props.modelValue,
  (visible) => {
    if (visible) {
      form.reason = ''
      formRef.value?.clearValidate()
    }
  }
)

function close(): void {
  if (submitting.value) return
  emit('update:modelValue', false)
}

/** 提交中禁止关闭弹窗（遮罩/Esc/X/取消都拦），防重复提交与状态不明 */
function beforeClose(done: () => void): void {
  if (submitting.value) return
  done()
}

async function submit(): Promise<void> {
  if (submitting.value) return
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    await refundOrder(props.order.id, form.reason.trim())
    ElMessage.success('退款申请已提交')
    emit('update:modelValue', false)
    emit('success')
  } catch {
    // 错误已由拦截器提示，弹窗保持打开方便修改后重试
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    title="申请退款"
    width="min(440px, calc(100vw - 32px))"
    :close-on-click-modal="false"
    :close-on-press-escape="!submitting"
    :show-close="!submitting"
    :before-close="beforeClose"
    @update:model-value="close"
  >
    <p class="refund-order">
      订单 {{ order.orderNo }}，金额
      <span class="refund-amount">{{ formatPrice(order.totalAmount) }}</span>
    </p>
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
      <el-form-item label="退款原因" prop="reason">
        <el-input
          v-model="form.reason"
          type="textarea"
          :rows="3"
          maxlength="200"
          show-word-limit
          placeholder="请说明退款原因，如：商品破损、不想要了"
          :disabled="submitting"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :disabled="submitting" @click="close">取消</el-button>
      <el-button type="primary" :loading="submitting" :disabled="submitting" @click="submit">
        {{ submitting ? '提交中…' : '提交退款申请' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="scss" src="../styles/RefundDialog.scss"></style>
