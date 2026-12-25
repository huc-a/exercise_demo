<template>
  <el-dialog
    v-model="visible"
    :title="form.id ? '编辑商品' : '新增商品'"
    width="min(560px, calc(100vw - 32px))"
    :close-on-click-modal="false"
    :before-close="handleBeforeClose"
    destroy-on-close
    @opened="focusFirst"
    @closed="restoreFocus"
  >
    <el-alert
      v-if="categories.length === 0"
      class="form-alert"
      type="warning"
      title="暂无分类，请先到分类管理新增分类后再添加商品。"
      show-icon
      :closable="false"
    />
    <el-form ref="formRef" :model="form" :rules="rules" label-width="90px" @submit.prevent="handleSave">
      <el-form-item label="分类" prop="categoryId">
        <el-select ref="firstFieldRef" v-model="form.categoryId" placeholder="请选择分类" class="form-full">
          <el-option
            v-for="cat in categories"
            :key="cat.id"
            :label="cat.name"
            :value="cat.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="名称" prop="name">
        <el-input v-model="form.name" placeholder="商品名称" maxlength="100" show-word-limit />
      </el-form-item>
      <el-form-item label="副标题">
        <el-input v-model="form.subtitle" placeholder="副标题（可选）" maxlength="200" />
      </el-form-item>
      <div class="form-row">
        <el-form-item label="价格" prop="price">
          <el-input-number
            v-model="form.price"
            :min="0"
            :precision="2"
            controls-position="right"
            :step="1"
            class="form-number"
          />
          <span class="form-unit">元</span>
        </el-form-item>
        <el-form-item label="库存" prop="stock" label-width="60px">
          <el-input-number v-model="form.stock" :min="0" :precision="0" controls-position="right" class="form-number" />
        </el-form-item>
      </div>
      <el-form-item label="图片URL" prop="imageUrl">
        <el-input v-model="form.imageUrl" placeholder="https://... 图片地址（可选）" clearable />
        <el-image
          v-if="form.imageUrl"
          lazy
          :src="form.imageUrl"
          alt="商品图片预览"
          fit="cover"
          class="form-thumb"
        >
          <template #error><span class="form-thumb__error">图片加载失败</span></template>
        </el-image>
      </el-form-item>
      <el-form-item label="商品描述">
        <el-input
          v-model="form.description"
          type="textarea"
          :rows="3"
          placeholder="商品详情描述（可选）"
          maxlength="1000"
          show-word-limit
        />
      </el-form-item>
      <el-form-item label="状态">
        <el-switch
          v-model="form.status"
          :active-value="1"
          :inactive-value="0"
          active-text="上架"
          inactive-text="下架"
          aria-label="商品上架状态"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :disabled="saving" @click="requestClose">取消</el-button>
      <el-button type="primary" native-type="submit" :loading="saving" @click="handleSave">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { createProduct, updateProduct } from '../services'
import { useUnsavedGuard } from '@/composables/useUnsavedGuard'
import { useDialogFocus } from '@/composables/useDialogFocus'
import type { FocusableField } from '@/composables/useDialogFocus'
import type { Category, Product, ProductPayload, ProductStatus } from '@/types'

interface ProductForm {
  id: number | null
  categoryId: number | undefined
  name: string
  subtitle: string
  description: string
  price: number
  stock: number
  imageUrl: string
  status: ProductStatus
}

const props = defineProps<{ categories: Category[] }>()
const emit = defineEmits<{ saved: [] }>()

const visible = ref<boolean>(false)
const saving = ref<boolean>(false)
const formRef = ref<FormInstance>()
const form = reactive<ProductForm>({
  id: null,
  categoryId: undefined,
  name: '',
  subtitle: '',
  description: '',
  price: 0,
  stock: 0,
  imageUrl: '',
  status: 1
})
const { markClean, confirmClose } = useUnsavedGuard(form)
const firstFieldRef = ref<FocusableField>()
const { captureTrigger, focusFirst, restoreFocus } = useDialogFocus(firstFieldRef)

const rules: FormRules<ProductForm> = {
  categoryId: [{ required: true, message: '请选择分类', trigger: 'change' }],
  name: [
    { required: true, message: '请输入商品名称', trigger: 'blur' },
    { pattern: /\S/, message: '商品名称不能全为空格', trigger: 'blur' }
  ],
  price: [{ required: true, message: '请输入价格', trigger: 'blur' }],
  stock: [{ required: true, message: '请输入库存', trigger: 'blur' }],
  imageUrl: [
    {
      validator: (_rule, value: string, callback) => {
        const url = value.trim()
        if (url && !/^https?:\/\//i.test(url)) callback(new Error('图片地址须以 http:// 或 https:// 开头'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

function openCreate(): void {
  Object.assign(form, {
    id: null,
    categoryId: props.categories[0]?.id,
    name: '',
    subtitle: '',
    description: '',
    price: 0,
    stock: 0,
    imageUrl: '',
    status: 1
  } satisfies ProductForm)
  markClean()
  captureTrigger()
  visible.value = true
}

function openEdit(row: Product): void {
  Object.assign(form, {
    id: row.id,
    categoryId: row.categoryId,
    name: row.name,
    subtitle: row.subtitle ?? '',
    description: row.description ?? '',
    price: Number(row.price || 0),
    stock: row.stock ?? 0,
    imageUrl: row.imageUrl ?? '',
    status: row.status === 1 ? 1 : 0
  } satisfies ProductForm)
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
    if (!valid || form.categoryId === undefined) return
    const payload: ProductPayload = {
      categoryId: form.categoryId,
      name: form.name.trim(),
      subtitle: form.subtitle.trim(),
      description: form.description.trim(),
      price: form.price,
      stock: form.stock,
      imageUrl: form.imageUrl.trim(),
      status: form.status
    }
    if (form.id) {
      await updateProduct(form.id, payload)
      ElMessage.success('商品已更新')
    } else {
      await createProduct(payload)
      ElMessage.success('商品已新增')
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

<style scoped lang="scss" src="../styles/ProductFormDialog.scss"></style>
