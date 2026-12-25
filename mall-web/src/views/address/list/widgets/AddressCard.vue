<script setup lang="ts">
import { computed } from 'vue'
import { Delete, Edit, Star } from '@element-plus/icons-vue'
import type { Address } from '@/types'

const props = defineProps<{ address: Address; acting: 'default' | 'delete' | null }>()
defineEmits<{
  edit: [address: Address]
  remove: [address: Address]
  setDefault: [address: Address]
}>()

const fullAddress = computed<string>(() =>
  [props.address.province, props.address.city, props.address.district, props.address.detail]
    .filter((part) => part.length > 0)
    .join(' ')
)
</script>

<template>
  <el-card shadow="never" class="address-card" :class="{ 'is-default': address.isDefault }">
    <div class="address-head">
      <span class="receiver">{{ address.receiverName }}</span>
      <span class="phone">{{ address.receiverPhone }}</span>
      <el-tag v-if="address.isDefault" size="small" type="success">默认地址</el-tag>
    </div>
    <p class="address-text">{{ fullAddress }}</p>
    <div class="actions">
      <el-button
        v-if="!address.isDefault"
        text
        :icon="Star"
        :loading="acting === 'default'"
        :disabled="acting !== null"
        :aria-label="`将${address.receiverName}的地址设为默认`"
        @click="$emit('setDefault', address)"
      >
        设为默认
      </el-button>
      <el-button
        text
        :icon="Edit"
        :disabled="acting !== null"
        :aria-label="`编辑${address.receiverName}的地址`"
        @click="$emit('edit', address)"
      >
        编辑
      </el-button>
      <el-button
        text
        type="danger"
        :icon="Delete"
        :loading="acting === 'delete'"
        :disabled="acting !== null"
        :aria-label="`删除${address.receiverName}的地址`"
        @click="$emit('remove', address)"
      >
        删除
      </el-button>
    </div>
  </el-card>
</template>

<style scoped lang="scss" src="../styles/AddressCard.scss"></style>
