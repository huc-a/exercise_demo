/**
 * 校验登录回跳地址，只允许站内路径，防开放重定向。
 * 拒绝：外站 URL、协议相对地址（//evil.com）、反斜杠绕过、控制字符，
 * 以及回跳到登录/注册页本身（避免死循环）。不合法时回首页。
 */
export function safeRedirectPath(value: unknown): string {
  if (typeof value !== 'string' || value.length === 0) return '/'
  if (!value.startsWith('/') || value.startsWith('//')) return '/'
  if (value.includes('\\') || /[\u0000-\u001f\u007f]/.test(value)) return '/'
  const pathname = value.split(/[?#]/)[0] ?? '/'
  if (pathname === '/login' || pathname === '/register') return '/'
  return value
}
