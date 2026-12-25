<template>
  <div class="order-detail">
    <dl class="order-detail__meta">
      <div class="order-detail__row">
        <dt>收货人</dt>
        <dd>{{ order.receiverName }}（<span class="num">{{ order.receiverPhone }}</span>）</dd>
      </div>
      <div v-if="order.discountAmount && order.discountAmount > 0" class="order-detail__row">
        <dt>优惠金额</dt>
        <dd class="num">-¥{{ formatMoney(order.discountAmount) }}</dd>
      </div>
      <div v-if="order.refundReason" class="order-detail__row">
        <dt>退款原因</dt>
        <dd class="order-detail__address">{{ order.refundReason }}</dd>
      </div>
      <div class="order-detail__row">
        <dt>收货地址</dt>
        <dd class="order-detail__address">{{ order.receiverAddress }}</dd>
      </div>
    </dl>
    <div class="order-detail__table">
      <el-table :data="order.items ?? []" border size="small">
        <template #empty>
          <el-empty description="该订单暂无商品明细" :image-size="60" />
        </template>
        <el-table-column label="图片" width="72" align="center">
          <template #default="{ row: item }: { row: OrderItem }">
            <ProductThumb :src="item.imageUrl" :alt="item.productName" size="sm" />
          </template>
        </el-table-column>
        <el-table-column label="商品" min-width="200">
          <template #default="{ row: item }: { row: OrderItem }">
            <span class="ellipsis order-detail__name" :title="item.productName">
              {{ item.productName }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="单价" width="110" align="right" header-align="right">
          <template #default="{ row: item }: { row: OrderItem }">
            <span class="num">¥{{ formatMoney(item.price) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="数量" width="80" align="center">
          <template #default="{ row: item }: { row: OrderItem }">
            <span class="num">{{ item.count }}</span>
          </template>
        </el-table-column>
        <el-table-column label="小计" width="120" align="right" header-align="right">
          <template #default="{ row: item }: { row: OrderItem }">
            <span class="num">¥{{ formatMoney(item.price * item.count) }}</span>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import ProductThumb from '@/components/ProductThumb.vue'
import { formatMoney } from '@/utils/format'
import type { Order, OrderItem } from '@/types'

defineProps<{ order: Order }>()
</script>

<style scoped lang="scss" src="../styles/OrderDetailTable.scss"></style>
