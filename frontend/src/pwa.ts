import { ref } from 'vue'

// 브라우저가 "앱으로 설치"를 제안할 수 있을 때(Chrome/Edge) 받아 두었다가, 화면의 설치 버튼으로 띄운다.
interface BeforeInstallPromptEvent extends Event {
  prompt(): Promise<void>
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>
}

let deferredPrompt: BeforeInstallPromptEvent | null = null
export const canInstall = ref(false)

export function setupPwa() {
  window.addEventListener('beforeinstallprompt', (event) => {
    event.preventDefault()
    deferredPrompt = event as BeforeInstallPromptEvent
    canInstall.value = true
  })
  window.addEventListener('appinstalled', () => {
    deferredPrompt = null
    canInstall.value = false
  })
  // 개발 서버(vite)에서는 서비스 워커를 등록하지 않는다
  if (import.meta.env.PROD && 'serviceWorker' in navigator) {
    window.addEventListener('load', () => {
      navigator.serviceWorker.register('/sw.js').catch(() => {
        // 등록 실패(HTTP 환경 등) 시 설치 기능만 빠지고 앱은 그대로 동작
      })
    })
  }
}

export async function promptInstall() {
  if (!deferredPrompt) return
  await deferredPrompt.prompt()
  await deferredPrompt.userChoice
  deferredPrompt = null
  canInstall.value = false
}
