import type { Ref } from 'vue'

/** EP 输入类组件共有的 focus 方法（el-input / el-select 均暴露） */
export interface FocusableField {
  focus: () => void
}

/**
 * 弹窗焦点管理：打开时记住触发元素、动画结束后聚焦首字段，
 * 关闭后把焦点还给触发元素（键盘用户不丢位置）。
 * 用法：open* 里先 captureTrigger() 再 visible=true；
 * el-dialog 绑 @opened="focusFirst" @closed="restoreFocus"。
 */
export function useDialogFocus(firstField: Ref<FocusableField | undefined>): {
  captureTrigger: () => void
  focusFirst: () => void
  restoreFocus: () => void
} {
  let trigger: HTMLElement | null = null

  function captureTrigger(): void {
    const active = document.activeElement
    trigger = active instanceof HTMLElement ? active : null
  }

  function focusFirst(): void {
    firstField.value?.focus()
  }

  function restoreFocus(): void {
    if (trigger && document.contains(trigger)) trigger.focus()
    trigger = null
  }

  return { captureTrigger, focusFirst, restoreFocus }
}
