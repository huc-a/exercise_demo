/**
 * 与后端契约一一对应的类型定义（契约固定，前端只做映射不改字段）。
 * 接口统一同源相对路径 /api/...，生产由 nginx 代理到网关。
 */

/** 登录用户（role 仅 ADMIN 可进入后台） */
export interface User {
  id: number
  username: string
  nickname: string | null
  role: string
}

export interface LoginRequest {
  username: string
  password: string
}

/** POST /api/auth/login */
export interface LoginResponse {
  token: string
  user: User
}

/** POST /api/users/change-password */
export interface ChangePasswordRequest {
  oldPassword: string
  newPassword: string
}

/** GET /api/admin/stats */
export interface AdminStats {
  orderCount: number
  paidOrderCount: number
  totalAmount: number
}

/** 分页结果 { total, records } */
export interface PageResult<T> {
  total: number
  records: T[]
}

export interface PageQuery {
  page: number
  size: number
}

/** 商品 status：1 上架，0 下架 */
export type ProductStatus = 0 | 1

export interface Product {
  id: number
  name: string
  subtitle: string | null
  description: string | null
  sales: number
  price: number
  stock: number
  categoryId: number
  categoryName: string | null
  imageUrl: string | null
  status: ProductStatus
}

/** POST / PUT /api/admin/products[/{id}] 请求体 */
export interface ProductPayload {
  categoryId: number
  name: string
  subtitle: string
  description: string
  price: number
  stock: number
  imageUrl: string
  status: ProductStatus
}

export interface ProductQuery extends PageQuery {
  keyword?: string
}

/** GET /api/categories */
export interface Category {
  id: number
  name: string
  sort: number
}

/** POST / PUT /api/admin/categories[/{id}] 请求体 */
export interface CategoryPayload {
  name: string
  sort: number
}

/** 订单状态枚举（后端固定四态） */
export type OrderStatus = 'UNPAID' | 'PAID' | 'SHIPPED' | 'CANCELLED' | 'REFUNDING' | 'REFUNDED'

export interface OrderItem {
  productId: number
  productName: string
  price: number
  count: number
  imageUrl: string | null
}

/** GET /api/admin/orders 记录 */
export interface Order {
  id: number
  orderNo: string
  userId: number
  totalAmount: number
  discountAmount: number | null
  refundReason: string | null
  status: OrderStatus
  receiverName: string
  receiverPhone: string
  receiverAddress: string
  createTime: string
  items: OrderItem[]
}

export interface OrderQuery extends PageQuery {
  status?: OrderStatus
}

/** 后端错误体 { message }；401 未登录 / 403 无权限 / 429 登录锁定 */
export interface ApiErrorBody {
  message?: string
}

/** GET /api/admin/stats/trend 近7天趋势 */
export interface StatsTrendItem {
  date: string
  orderCount: number
  amount: number
}

/** GET /api/admin/stats/categories 分类销售额 */
export interface StatsCategoryItem {
  categoryName: string
  amount: number
  orderCount: number
}

/** 用户 status：1 正常，0 禁用 */
export type UserStatus = 0 | 1

/** GET /api/admin/users 记录 */
export interface AdminUser {
  id: number
  username: string
  nickname: string | null
  role: string
  status: UserStatus
  createTime: string
}

export interface AdminUserQuery extends PageQuery {
  keyword?: string
}

/** 优惠券类型：满减 / 折扣 */
export type CouponType = 'FULL_REDUCTION' | 'DISCOUNT'

/** 优惠券 status：1 启用，0 停用 */
export type CouponStatus = 0 | 1

/** GET /api/admin/coupons 记录 */
export interface Coupon {
  id: number
  name: string
  type: CouponType
  threshold: number
  discountValue: number
  totalCount: number
  claimedCount: number
  startTime: string
  endTime: string
  status: CouponStatus
}

/** POST / PUT /api/admin/coupons[/{id}] 请求体 */
export interface CouponPayload {
  name: string
  type: CouponType
  threshold: number
  discountValue: number
  totalCount: number
  startTime: string
  endTime: string
  status: CouponStatus
}

export interface CouponQuery extends PageQuery {
  keyword?: string
}

/** GET /api/admin/reviews 记录 */
export interface Review {
  id: number
  productId: number
  productName: string | null
  userId: number
  username: string | null
  nickname: string | null
  rating: number
  content: string
  createTime: string
}

export interface ReviewQuery extends PageQuery {
  keyword?: string
}
