<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { createAddress, updateAddress } from '../services'
import type { Address, AddressPayload } from '@/types'

// 新增/编辑地址弹窗：address 为 null 时新增；未保存关闭先确认
const props = defineProps<{ modelValue: boolean; address: Address | null }>()
const emit = defineEmits<{ 'update:modelValue': [value: boolean]; saved: [] }>()

const formRef = ref<FormInstance | null>(null)
const submitting = ref(false)
const form = reactive<AddressPayload>({
  receiverName: '',
  receiverPhone: '',
  province: '',
  city: '',
  district: '',
  detail: '',
  isDefault: false
})
let snapshot = ''

const title = computed<string>(() => (props.address ? '编辑收货地址' : '新增收货地址'))
const dirty = computed<boolean>(() => JSON.stringify(form) !== snapshot)

const rules: FormRules = {
  receiverName: [{ required: true, message: '请填写收货人', trigger: 'blur' }],
  receiverPhone: [
    { required: true, message: '请填写手机号', trigger: 'blur' },
    { pattern: /^1\d{10}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  province: [{ required: true, message: '请填写省份', trigger: 'blur' }],
  city: [{ required: true, message: '请填写城市', trigger: 'blur' }],
  district: [{ required: true, message: '请填写区/县', trigger: 'blur' }],
  detail: [{ required: true, message: '请填写详细地址', trigger: 'blur' }]
}

watch(
  () => props.modelValue,
  (open) => {
    if (!open) return
    const source = props.address
    form.receiverName = source?.receiverName ?? ''
    form.receiverPhone = source?.receiverPhone ?? ''
    form.province = source?.province ?? ''
    form.city = source?.city ?? ''
    form.district = source?.district ?? ''
    form.detail = source?.detail ?? ''
    form.isDefault = source?.isDefault ?? false
    snapshot = JSON.stringify(form)
    formRef.value?.clearValidate()
  }
)

/** 关闭拦截：提交中不关；有未保存修改先确认放弃 */
async function beforeClose(done: () => void): Promise<void> {
  if (submitting.value) return
  if (!dirty.value) {
    done()
    return
  }
  try {
    await ElMessageBox.confirm('有未保存的修改，确定要放弃吗？', '未保存提醒', {
      confirmButtonText: '放弃修改',
      cancelButtonText: '继续编辑',
      type: 'warning',
      closeOnClickModal: false
    })
    done()
  } catch {
    // 继续编辑，不关闭
  }
}

async function submit(): Promise<void> {
  if (submitting.value) return
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  const payload: AddressPayload = {
    receiverName: form.receiverName.trim(),
    receiverPhone: form.receiverPhone.trim(),
    province: form.province.trim(),
    city: form.city.trim(),
    district: form.district.trim(),
    detail: form.detail.trim(),
    isDefault: form.isDefault
  }
  submitting.value = true
  try {
    if (props.address) await updateAddress(props.address.id, payload)
    else await createAddress(payload)
    ElMessage.success(props.address ? '地址已更新' : '地址已添加')
    snapshot = JSON.stringify(form)
    emit('saved')
    emit('update:modelValue', false)
  } catch {
    // 错误已由拦截器提示，弹窗保留方便修改重试
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    :title="title"
    width="min(560px, calc(100vw - 32px))"
    :close-on-click-modal="false"
    :before-close="beforeClose"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
      <div class="form-row">
        <el-form-item label="收货人" prop="receiverName">
          <el-input v-model="form.receiverName" placeholder="请输入收货人姓名" autocomplete="name" clearable />
        </el-form-item>
        <el-form-item label="手机号" prop="receiverPhone">
          <el-input
            v-model="form.receiverPhone"
            placeholder="请输入 11 位手机号"
            maxlength="11"
            inputmode="numeric"
            autocomplete="tel"
            clearable
          />
        </el-form-item>
      </div>
      <div class="form-row form-row--region">
        <el-form-item label="省份" prop="province">
          <el-input v-model="form.province" placeholder="如 广东省" autocomplete="address-level1" />
        </el-form-item>
        <el-form-item label="城市" prop="city">
          <el-input v-model="form.city" placeholder="如 深圳市" autocomplete="address-level2" />
        </el-form-item>
        <el-form-item label="区/县" prop="district">
          <el-input v-model="form.district" placeholder="如 南山区" autocomplete="address-level3" />
        </el-form-item>
      </div>
      <el-form-item label="详细地址" prop="detail">
        <el-input
          v-model="form.detail"
          type="textarea"
          :rows="2"
          placeholder="街道、门牌号、楼栋房号等"
          autocomplete="street-address"
        />
      </el-form-item>
      <el-form-item label="设为默认地址">
        <el-switch v-model="form.isDefault" aria-label="设为默认地址" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :disabled="submitting" @click="beforeClose(() => emit('update:modelValue', false))">
        取消
      </el-button>
      <el-button type="primary" :loading="submitting" :disabled="submitting" @click="submit">
        保存
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="scss" src="../styles/AddressFormDialog.scss"></style>
