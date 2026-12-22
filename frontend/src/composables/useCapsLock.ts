import { onBeforeUnmount, onMounted, ref } from 'vue'

/**
 * Caps Lock 켜짐 여부.
 * 브라우저는 페이지가 열릴 때 Caps Lock 상태를 알려주지 않으므로, 키 입력이나 클릭이 있을 때 상태를 읽어 갱신한다.
 */
export function useCapsLock() {
  const capsLockOn = ref(false)

  function update(event: KeyboardEvent | MouseEvent) {
    if (typeof event.getModifierState === 'function') {
      capsLockOn.value = event.getModifierState('CapsLock')
    }
  }

  onMounted(() => {
    window.addEventListener('keydown', update)
    window.addEventListener('keyup', update)
    window.addEventListener('mousedown', update)
  })
  onBeforeUnmount(() => {
    window.removeEventListener('keydown', update)
    window.removeEventListener('keyup', update)
    window.removeEventListener('mousedown', update)
  })

  return { capsLockOn }
}
