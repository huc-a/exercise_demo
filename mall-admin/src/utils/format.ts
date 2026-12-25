/** 金额格式化：保留两位小数 */
export function formatMoney(value: number | null | undefined): string {
  return Number(value || 0).toFixed(2)
}

/** 时间格式化：后端 ISO 字符串 / 时间戳统一为 yyyy-MM-dd HH:mm:ss */
export function formatTime(value: string | number | null | undefined): string {
  if (value === null || value === undefined || value === '') return '-'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value).replace('T', ' ')
  const pad = (n: number): string => String(n).padStart(2, '0')
  return (
    `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ` +
    `${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
  )
}
