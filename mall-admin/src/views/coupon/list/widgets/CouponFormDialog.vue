<template>
  <el-dialog
    v-model="visible"
    :title="form.id ? '编辑优惠券' : '新增优惠券'"
    width="min(600px, calc(100vw - 32px))"
    :close-on-click-modal="false"
    :before-close="handleBeforeClose"
    destroy-on-close
    @opened="focusFirst"
    @closed="restoreFocus"
  >
    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-width="96px"
      @submit.prevent="handleSave"
    >
      <el-form-item label="名称" prop="name">
        <el-input
          ref="firstFieldRef"
          v-model="form.name"
          placeholder="如：新人满减券"
          maxlength="60"
          show-word-limit
        />
      </el-form-item>
      <el-form-item label="类型" prop="type">
        <el-radio-group v-model="form.type" aria-label="优惠券类型" @change="handleTypeChange">
          <el-radio-button value="FULL_REDUCTION">满减券</el-radio-button>
          <el-radio-button value="DISCOUNT">折扣券</el-radio-button>
        </el-radio-group>
      </el-form-item>
      <div class="form-row">
        <el-form-item label="使用门槛" prop="threshold">
          <el-input-number
            v-model="form.threshold"
            :min="0"
            :precision="2"
            controls-position="right"
            class="form-number"
          />
          <span class="form-unit">元</span>
          <p class="form-hint">订单金额达到门槛才可使用，0 表示无门槛</p>
        </el-form-item>
        <el-form-item :label="form.type === 'DISCOUNT' ? '折扣率' : '减免金额'" prop="discountValue">
          <el-input-number
            v-model="form.discountValue"
            :min="0"
            :max="form.type === 'DISCOUNT' ? 1 : undefined"
            :precision="form.type === 'DISCOUNT' ? 2 : 2"
            :step="form.type === 'DISCOUNT' ? 0.05 : 1"
            controls-position="right"
            class="form-number"
          />
          <span class="form-unit">{{ form.type === 'DISCOUNT' ? '（0~1）' : '元' }}</span>
          <p class="form-hint">{{ COUPON_TYPE_MAP[form.type].valueHint }}</p>
        </el-form-item>
      </div>
      <el-form-item label="发放总量" prop="totalCount">
        <el-input-number
          v-model="form.totalCount"
          :min="1"
          :precision="0"
          controls-position="right"
          class="form-number"
        />
        <span class="form-unit">张</span>
        <p v-if="form.id" class="form-hint">已领取 {{ claimedCount }} 张，总量不能小于已领取数</p>
      </el-form-item>
      <el-form-item label="有效期" prop="timeRange">
        <el-date-picker
          v-model="form.timeRange"
          type="datetimerange"
          range-separator="至"
          start-placeholder="开始时间"
          end-placeholder="结束时间"
          value-format="YYYY-MM-DD HH:mm:ss"
          class="form-full"
          aria-label="优惠券有效期"
        />
      </el-form-item>
      <el-form-item label="状态">
        <el-switch
          v-model="form.status"
          :active-value="1"
          :inactive-value="0"
          active-text="启用"
          inactive-text="停用"
          aria-label="优惠券启用状态"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :disabled="saving" @click="requestClose">取消</el-button>
      <el-button type="primary" native-type="submit" :loading="saving" @click="handleSave">
        保存
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance } from 'element-plus'
import { COUPON_TYPE_MAP } from '../constants'
import { createCoupon, updateCoupon } from '../services'
import { useCouponForm } from '../composables/useCouponForm'
import { useUnsavedGuard } from '@/composables/useUnsavedGuard'
import { useDialogFocus } from '@/composables/useDialogFocus'
import type { FocusableField } from '@/composables/useDialogFocus'
import type { Coupon, CouponPayload } from '@/types'

const emit = defineEmits<{ saved: [] }>()

const visible = ref<boolean>(false)
const saving = ref<boolean>(false)
const formRef = ref<FormInstance>()
const { form, claimedCount, rules, fillCreate, fillEdit } = useCouponForm()
const { markClean, confirmClose } = useUnsavedGuard(form)
const firstFieldRef = ref<FocusableField>()
const { captureTrigger, focusFirst, restoreFocus } = useDialogFocus(firstFieldRef)

function handleTypeChange(): void {
  // 类型切换后折扣值含义变了，清零重填并清掉旧校验结果
  form.discountValue = 0
  formRef.value?.clearValidate('discountValue')
}

function openCreate(): void {
  fillCreate()
  markClean()
  captureTrigger()
  visible.value = true
}

function openEdit(row: Coupon): void {
  fillEdit(row)
  markClean()
  captureTrigger()
  visible.value = true
}

async function requestClose(): Promise<void> {
  if (saving.value) return
  if (await confirmClose()) visible.value = false
}

function handleBeforeClose(done: () => void): void {
  if (saving.value) return
  void confirmClose().then((allow) => {
    if (allow) done()
  })
}

async function handleSave(): Promise<void> {
  if (saving.value) return
  saving.value = true
  try {
    const valid = await formRef.value?.validate().catch(() => false)
    if (!valid || !form.timeRange) return
    const payload: CouponPayload = {
      name: form.name.trim(),
      type: form.type,
      threshold: form.threshold,
      discountValue: form.discountValue,
      totalCount: form.totalCount,
      startTime: form.timeRange[0],
      endTime: form.timeRange[1],
      status: form.status
    }
    if (form.id) {
      await updateCoupon(form.id, payload)
      ElMessage.success('优惠券已更新')
    } else {
      await createCoupon(payload)
      ElMessage.success('优惠券已新增')
    }
    markClean()
    visible.value = false
    emit('saved')
  } catch {
    // 错误提示已由拦截器弹出，弹窗保留供修正
  } finally {
    saving.value = false
  }
}

defineExpose({ openCreate, openEdit })
</script>

<style scoped lang="scss" src="../styles/CouponFormDialog.scss"></style>
