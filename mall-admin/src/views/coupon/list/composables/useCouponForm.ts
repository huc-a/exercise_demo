import { reactive, ref } from 'vue'
import type { Ref } from 'vue'
import type { FormRules } from 'element-plus'
import type { Coupon, CouponStatus, CouponType } from '@/types'

export interface CouponForm {
  id: number | null
  name: string
  type: CouponType
  threshold: number
  discountValue: number
  totalCount: number
  timeRange: [string, string] | null
  status: CouponStatus
}

function defaultRange(): [string, string] {
  const start = new Date()
  const end = new Date(start.getTime() + 30 * 24 * 3600 * 1000)
  const fmt = (d: Date): string => {
    const pad = (n: number): string => String(n).padStart(2, '0')
    return (
      `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ` +
      `${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
    )
  }
  return [fmt(start), fmt(end)]
}

/** 优惠券表单状态与校验（类型切换时折扣值含义不同，校验随之变化） */
export function useCouponForm(): {
  form: CouponForm
  claimedCount: Ref<number>
  rules: FormRules<CouponForm>
  fillCreate: () => void
  fillEdit: (row: Coupon) => void
} {
  const claimedCount = ref<number>(0)
  const form = reactive<CouponForm>({
    id: null,
    name: '',
    type: 'FULL_REDUCTION',
    threshold: 0,
    discountValue: 0,
    totalCount: 100,
    timeRange: null,
    status: 1
  })

  const rules: FormRules<CouponForm> = {
    name: [
      { required: true, message: '请输入优惠券名称', trigger: 'blur' },
      { pattern: /\S/, message: '名称不能全为空格', trigger: 'blur' }
    ],
    threshold: [{ required: true, message: '请输入使用门槛', trigger: 'blur' }],
    discountValue: [
      {
        validator: (_rule, value: number, callback) => {
          if (value === null || value === undefined || value <= 0) {
            callback(new Error(form.type === 'DISCOUNT' ? '折扣率须大于 0' : '减免金额须大于 0'))
          } else if (form.type === 'DISCOUNT' && value >= 1) {
            callback(new Error('折扣率须小于 1，如 0.85 表示八五折'))
          } else if (
            form.type === 'FULL_REDUCTION' &&
            form.threshold > 0 &&
            value >= form.threshold
          ) {
            callback(new Error('减免金额应小于使用门槛'))
          } else {
            callback()
          }
        },
        trigger: 'blur'
      }
    ],
    totalCount: [
      {
        validator: (_rule, value: number, callback) => {
          if (!value || value < 1) callback(new Error('发放总量至少 1 张'))
          else if (value < claimedCount.value) callback(new Error('总量不能小于已领取数'))
          else callback()
        },
        trigger: 'blur'
      }
    ],
    timeRange: [{ required: true, message: '请选择有效期', trigger: 'change' }]
  }

  function fillCreate(): void {
    Object.assign(form, {
      id: null,
      name: '',
      type: 'FULL_REDUCTION',
      threshold: 100,
      discountValue: 10,
      totalCount: 100,
      timeRange: defaultRange(),
      status: 1
    } satisfies CouponForm)
    claimedCount.value = 0
  }

  function fillEdit(row: Coupon): void {
    Object.assign(form, {
      id: row.id,
      name: row.name,
      type: row.type,
      threshold: Number(row.threshold || 0),
      discountValue: Number(row.discountValue || 0),
      totalCount: row.totalCount ?? 0,
      timeRange: row.startTime && row.endTime ? [row.startTime, row.endTime] : null,
      status: row.status === 1 ? 1 : 0
    } satisfies CouponForm)
    claimedCount.value = row.claimedCount ?? 0
  }

  return { form, claimedCount, rules, fillCreate, fillEdit }
}
