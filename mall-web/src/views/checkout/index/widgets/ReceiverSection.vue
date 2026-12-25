<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import type { Address } from '@/types'

interface ReceiverInfo {
  receiverName: string
  receiverPhone: string
  receiverAddress: string
}

const props = defineProps<{ addresses: Address[]; loading: boolean; loadError: boolean }>()
const emit = defineEmits<{ retry: []; submit: [] }>()

const router = useRouter()
// 默认先展示地址簿模式（加载中显示骨架）；加载完无地址且用户没手动切换过，自动落到手动填写
const mode = ref<'book' | 'manual'>('book')
const modeTouched = ref(false)
const selectedId = ref<number | null>(null)
const formRef = ref<FormInstance | null>(null)
const form = reactive({ receiverName: '', receiverPhone: '', receiverAddress: '' })

const rules: FormRules = {
  receiverName: [{ required: true, message: '请填写收货人', trigger: 'blur' }],
  receiverPhone: [
    { required: true, message: '请填写手机号', trigger: 'blur' },
    { pattern: /^1\d{10}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  receiverAddress: [{ required: true, message: '请填写收货地址', trigger: 'blur' }]
}

function onModeChange(value: string | number | boolean | undefined): void {
  modeTouched.value = true
  mode.value = value === 'manual' ? 'manual' : 'book'
}

// 地址簿就绪后：预选默认地址（无默认取第一条）；无地址则默认手动填写
watch(
  () => props.addresses,
  (list) => {
    if (!list.some((item) => item.id === selectedId.value)) {
      selectedId.value = list.find((item) => item.isDefault)?.id ?? list[0]?.id ?? null
    }
    if (!modeTouched.value && !props.loading) {
      mode.value = list.length > 0 ? 'book' : 'manual'
    }
  },
  { immediate: true }
)
// 加载失败同样落到手动填写，不阻塞下单
watch(
  () => props.loadError,
  (failed) => {
    if (failed && !modeTouched.value) mode.value = 'manual'
  }
)

function fullAddress(address: Address): string {
  return [address.province, address.city, address.district, address.detail]
    .filter((part) => part.trim().length > 0)
    .join('')
}

/** 表单回车提交（地址多行文本框内回车仍换行） */
function onFormEnter(event: KeyboardEvent): void {
  const target = event.target as HTMLElement | null
  if (target?.tagName === 'TEXTAREA') return
  emit('submit')
}

/**
 * 取收货信息并按当前模式校验：
 * 地址簿模式只校验已选地址（不校验手填表单），手动模式校验表单；不通过返回 null。
 */
async function getReceiver(): Promise<ReceiverInfo | null> {
  if (mode.value === 'book') {
    const selected = props.addresses.find((item) => item.id === selectedId.value)
    if (!selected) {
      ElMessage.warning('请选择收货地址，或切换到手动填写')
      return null
    }
    return {
      receiverName: selected.receiverName,
      receiverPhone: selected.receiverPhone,
      receiverAddress: fullAddress(selected)
    }
  }
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return null
  return {
    receiverName: form.receiverName.trim(),
    receiverPhone: form.receiverPhone.trim(),
    receiverAddress: form.receiverAddress.trim()
  }
}

defineExpose({ getReceiver })
</script>

<template>
  <el-card shadow="never" class="card">
    <div class="section-head">
      <h2 class="section-title">收货信息</h2>
      <el-radio-group
        :model-value="mode"
        size="small"
        aria-label="收货信息填写方式"
        @change="onModeChange"
      >
        <el-radio-button value="book">地址簿选择</el-radio-button>
        <el-radio-button value="manual">手动填写</el-radio-button>
      </el-radio-group>
    </div>

    <template v-if="mode === 'book'">
      <el-skeleton v-if="loading" :rows="2" animated />
      <el-alert
        v-else-if="loadError"
        type="warning"
        :closable="false"
        show-icon
        title="地址簿加载失败，可切换到手动填写，或重试加载"
      >
        <el-button size="small" class="alert-action" @click="$emit('retry')">重新加载</el-button>
      </el-alert>
      <div v-else-if="addresses.length === 0" class="empty-tip">
        <p>地址簿里还没有收货地址。</p>
        <el-button type="primary" plain @click="router.push('/addresses')">去添加地址</el-button>
        <span class="empty-hint">也可以切换到手动填写本次下单</span>
      </div>
      <div v-else class="address-list" role="radiogroup" aria-label="选择收货地址">
        <label
          v-for="address in addresses"
          :key="address.id"
          class="address-card"
          :class="{ selected: selectedId === address.id }"
        >
          <input
            v-model="selectedId"
            type="radio"
            class="visually-hidden"
            name="receiver-address"
            :value="address.id"
          />
          <span class="address-main">
            <span class="address-name">{{ address.receiverName }}</span>
            <span class="address-phone">{{ address.receiverPhone }}</span>
            <el-tag v-if="address.isDefault" size="small" type="primary">默认</el-tag>
          </span>
          <span class="address-detail">{{ fullAddress(address) }}</span>
        </label>
      </div>
      <p v-if="!loading && !loadError && addresses.length > 0" class="manage-link">
        <el-button text type="primary" size="small" @click="router.push('/addresses')">
          管理收货地址
        </el-button>
      </p>
    </template>

    <template v-else>
      <p v-if="!loading && !loadError && addresses.length === 0" class="empty-tip-inline">
        还没有保存的收货地址，
        <el-button text type="primary" size="small" @click="router.push('/addresses')">
          去地址簿添加
        </el-button>
        后下次可直接选择；本次可手动填写。
      </p>
      <p v-else-if="loadError" class="empty-tip-inline">
        地址簿加载失败，本次可手动填写，或
        <el-button text type="primary" size="small" @click="$emit('retry')">重新加载地址簿</el-button>
      </p>
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        @keyup.enter="onFormEnter"
      >
        <el-form-item label="收货人" prop="receiverName">
          <el-input
            v-model="form.receiverName"
            placeholder="请输入收货人姓名"
            size="large"
            clearable
            autocomplete="name"
          />
        </el-form-item>
        <el-form-item label="手机号" prop="receiverPhone">
          <el-input
            v-model="form.receiverPhone"
            placeholder="请输入 11 位手机号"
            maxlength="11"
            autocomplete="tel"
            inputmode="numeric"
            size="large"
            clearable
          />
        </el-form-item>
        <el-form-item label="收货地址" prop="receiverAddress">
          <el-input
            v-model="form.receiverAddress"
            type="textarea"
            :rows="3"
            placeholder="省/市/区/街道/门牌号"
            autocomplete="street-address"
          />
        </el-form-item>
      </el-form>
    </template>
  </el-card>
</template>

<style scoped lang="scss" src="../styles/ReceiverSection.scss"></style>
