import type { CouponType } from '@/types'

/** 优惠券类型文案与折扣值含义提示 */
export const COUPON_TYPE_MAP: Record<CouponType, { text: string; valueHint: string }> = {
  FULL_REDUCTION: { text: '满减券', valueHint: '减免金额（元），如填 20 表示减 20 元' },
  DISCOUNT: { text: '折扣券', valueHint: '折扣率（0~1），如填 0.85 表示八五折' }
}

/** 优惠面额展示文案 */
export function couponValueText(type: CouponType, discountValue: number): string {
  if (type === 'DISCOUNT') {
    const zhe = discountValue * 10
    return `${Number.isInteger(zhe) ? zhe.toFixed(0) : zhe.toFixed(1)} 折`
  }
  return `减 ¥${Number(discountValue || 0).toFixed(2)}`
}
