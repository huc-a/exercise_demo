import { computed, ref } from 'vue'
import type { ComputedRef } from 'vue'
import { ElMessageBox } from 'element-plus'

/**
 * 未保存弹窗关闭提醒：打开时拍快照，关闭前若表单已改动则二次确认。
 * 用法：markClean(form) 在打开/保存成功后调用；before-close 与取消按钮
 * 都走 confirmClose(done) —— 返回 true 表示允许关闭。
 */
export function useUnsavedGuard<T extends object>(form: T): {
  dirty: ComputedRef<boolean>
  markClean: () => void
  confirmClose: () => Promise<boolean>
} {
  const snapshot = ref<string>(JSON.stringify(form))
  const dirty = computed<boolean>(() => JSON.stringify(form) !== snapshot.value)

  function markClean(): void {
    snapshot.value = JSON.stringify(form)
  }

  async function confirmClose(): Promise<boolean> {
    if (!dirty.value) return true
    try {
      await ElMessageBox.confirm('表单已修改但尚未保存，确定放弃修改并关闭吗？', '未保存提醒', {
        type: 'warning',
        confirmButtonText: '放弃修改',
        cancelButtonText: '继续编辑',
        confirmButtonClass: 'el-button--danger'
      })
      return true
    } catch {
      return false
    }
  }

  return { dirty, markClean, confirmClose }
}
