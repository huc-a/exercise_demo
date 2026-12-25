/** 防抖：返回可调用、可取消的函数（搜索输入用） */
export interface Debounced<A extends unknown[]> {
  (...args: A): void
  cancel: () => void
}

export function debounce<A extends unknown[]>(
  fn: (...args: A) => void,
  wait = 400
): Debounced<A> {
  let timer: ReturnType<typeof setTimeout> | undefined
  const debounced = ((...args: A): void => {
    if (timer !== undefined) clearTimeout(timer)
    timer = setTimeout(() => fn(...args), wait)
  }) as Debounced<A>
  debounced.cancel = (): void => {
    if (timer !== undefined) clearTimeout(timer)
    timer = undefined
  }
  return debounced
}
