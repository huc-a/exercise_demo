import { http } from '@/services/http'
import type { Address, AddressPayload } from '@/types'

function asRecord(value: unknown): Record<string, unknown> {
  return typeof value === 'object' && value !== null
    ? (value as Record<string, unknown>)
    : {}
}

function asString(value: unknown): string {
  return typeof value === 'string' ? value : ''
}

/** isDefault 后端可能返回 boolean 或 1/0（或数字字符串），归一为 boolean */
function asBoolean(value: unknown): boolean {
  return value === true || value === 1 || value === '1'
}

function normalizeAddress(raw: unknown): Address | null {
  const record = asRecord(raw)
  const id = typeof record.id === 'number' ? record.id : Number(record.id)
  if (!Number.isFinite(id)) return null
  return {
    id,
    receiverName: asString(record.receiverName),
    receiverPhone: asString(record.receiverPhone),
    province: asString(record.province),
    city: asString(record.city),
    district: asString(record.district),
    detail: asString(record.detail),
    isDefault: asBoolean(record.isDefault ?? record.defaultFlag)
  }
}

export async function fetchAddresses(signal: AbortSignal): Promise<Address[]> {
  const raw: unknown = await http.get<unknown>('/api/users/addresses', { signal })
  const list = Array.isArray(raw) ? raw : []
  const addresses = list
    .map(normalizeAddress)
    .filter((item): item is Address => item !== null)
  // 默认地址排最前，其余保持后端顺序
  return addresses.sort((a, b) => Number(b.isDefault) - Number(a.isDefault))
}

export function createAddress(payload: AddressPayload): Promise<unknown> {
  return http.post<unknown>('/api/users/addresses', payload)
}

export function updateAddress(id: number, payload: AddressPayload): Promise<unknown> {
  return http.put<unknown>(`/api/users/addresses/${id}`, payload)
}

export function deleteAddress(id: number): Promise<unknown> {
  return http.delete<unknown>(`/api/users/addresses/${id}`)
}

export function setDefaultAddress(id: number): Promise<unknown> {
  return http.post<unknown>(`/api/users/addresses/${id}/default`)
}
