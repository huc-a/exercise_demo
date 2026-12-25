// 与后端契约一一对应的类型定义（契约固定，前端只做映射不改字段）。

export interface User {
  id: number
  username: string
  nickname: string | null
  role: string
}

export interface AuthResponse {
  token: string
  user: User
}

export interface LoginPayload {
  username: string
  password: string
}

export interface RegisterPayload extends LoginPayload {
  nickname?: string
}

export interface Category {
  id: number
  name: string
  sort: number
}

export interface Product {
  id: number
  name: string
  subtitle: string | null
  price: number
  stock: number
  categoryId: number
  categoryName: string | null
  imageUrl: string | null
  /** 商品状态：1 上架 / 0 下架 */
  status: number
  /** 商品详情描述（详情接口新增，列表可能不返回） */
  description?: string | null
  /** 销量 */
  sales?: number | null
}

export interface PageResult<T> {
  total: number
  records: T[]
}

export type OrderStatus = 'UNPAID' | 'PAID' | 'SHIPPED' | 'CANCELLED' | 'REFUNDING' | 'REFUNDED'

export interface OrderItem {
  productId: number
  productName?: string | null
  name?: string | null
  price: number
  count: number
}

export interface Order {
  id: number
  orderNo: string
  totalAmount: number
  status: OrderStatus
  createTime: string | null
  receiverName?: string | null
  receiverPhone?: string | null
  receiverAddress?: string | null
  /** 优惠金额（用券时返回） */
  discountAmount?: number | null
  /** 优惠前原价 */
  originalAmount?: number | null
  items: OrderItem[]
}

export interface CreateOrderPayload {
  items: Array<{ productId: number; count: number }>
  receiverName: string
  receiverPhone: string
  receiverAddress: string
  /** 使用的我的优惠券 id（可选） */
  userCouponId?: number
}

/** 收货地址 */
export interface Address {
  id: number
  receiverName: string
  receiverPhone: string
  province: string
  city: string
  district: string
  detail: string
  /** 是否默认地址（后端可能返回 boolean 或 1/0，服务层归一为 boolean） */
  isDefault: boolean
}

export interface AddressPayload {
  receiverName: string
  receiverPhone: string
  province: string
  city: string
  district: string
  detail: string
  isDefault?: boolean
}

/** 商品评价 */
export interface Review {
  id: number
  username: string
  rating: number
  content: string
  createTime: string | null
}

export interface ReviewsResult {
  total: number
  records: Review[]
  avgRating: number
}

/** 优惠券（可领取列表） */
export interface Coupon {
  id: number
  name: string
  /** 面额（元） */
  amount: number
  /** 使用门槛：满多少可用，0 表示无门槛 */
  threshold: number
  /** 当前用户是否已领取 */
  claimed: boolean
  expireTime: string | null
  description: string | null
}

/** 我的优惠券 */
export interface UserCoupon {
  id: number
  couponId: number
  name: string
  amount: number
  threshold: number
  /** UNUSED 未使用 / USED 已使用 / EXPIRED 已过期（未知值原样透传） */
  status: string
  expireTime: string | null
}

/** 个人中心资料（字段以契约 /api/users/profile 为准，统计字段可能缺失） */
export interface Profile extends User {
  orderCount?: number | null
  favoriteCount?: number | null
  couponCount?: number | null
  createTime?: string | null
}

/** 订单时间线节点 */
export interface TimelineNode {
  status: string
  label: string
  time: string | null
}

/** 后端统一错误体：{ message } */
export interface ApiErrorBody {
  message?: string
}

/** 购物车条目（localStorage 持久化，字段为加入时的商品快照） */
export interface CartItem {
  productId: number
  name: string
  price: number
  imageUrl: string | null
  count: number
}

/** 通知接口返回 JSON 字符串数组，逐条解析后的结构（字段均可能缺失） */
export interface NotificationPayload {
  title?: string
  message?: string
  orderNo?: string
  orderId?: number
  totalAmount?: number
  money?: number
  createTime?: string
  time?: string
}

export interface NotificationItem {
  raw: string
  data: NotificationPayload | null
}
