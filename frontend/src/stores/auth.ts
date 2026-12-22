import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { authApi } from '@/api/auth'

export const useAuthStore = defineStore('auth', () => {
  // accessToken은 짧은 수명(15분)의 JWT라 localStorage에 두지 않고 메모리에만 보관한다.
  // 새로고침/재방문 시에는 HttpOnly 리프레시 쿠키로 restoreSession()이 조용히 복원한다.
  const accessToken = ref<string | null>(null)
  const username = ref<string | null>(localStorage.getItem('username'))
  const role = ref<string | null>(localStorage.getItem('role'))
  const initialized = ref(false)

  let refreshInFlight: Promise<string> | null = null

  const isLoggedIn = computed(() => !!accessToken.value)
  const isAdmin = computed(() => role.value === 'ADMIN')

  function setSession(data: { accessToken: string; username: string; role: string }) {
    accessToken.value = data.accessToken
    username.value = data.username
    role.value = data.role
    localStorage.setItem('username', data.username)
    localStorage.setItem('role', data.role)
  }

  function clearSession() {
    accessToken.value = null
    username.value = null
    role.value = null
    localStorage.removeItem('username')
    localStorage.removeItem('role')
  }

  async function login(reqUsername: string, password: string, rememberUsername: boolean, keepLoggedIn = true) {
    const data = await authApi.login(reqUsername, password, keepLoggedIn)
    setSession(data)
    localStorage.setItem('keepLoggedIn', keepLoggedIn ? 'Y' : 'N')
    if (rememberUsername) {
      localStorage.setItem('savedUsername', reqUsername)
    } else {
      localStorage.removeItem('savedUsername')
    }
  }

  async function signup(reqUsername: string, password: string, email?: string) {
    const data = await authApi.signup(reqUsername, password, email)
    setSession(data)
  }

  // 서버가 기존 리프레시 토큰을 모두 폐기하고 새 토큰 쌍을 내려주므로 현재 세션은 그대로 유지된다.
  async function changePassword(currentPassword: string, newPassword: string) {
    const data = await authApi.changePassword(currentPassword, newPassword)
    setSession(data)
  }

  async function logout() {
    try {
      await authApi.logout()
    } finally {
      clearSession()
    }
  }

  // 동시에 여러 401이 발생해도 refresh 호출은 한 번만 나가도록 in-flight 프라미스를 공유한다(RTR은 토큰당 1회만 회전 가능).
  function refreshAccessToken(): Promise<string> {
    if (!refreshInFlight) {
      refreshInFlight = authApi
        .refresh()
        .then((data) => {
          setSession(data)
          return data.accessToken
        })
        .catch((err) => {
          clearSession()
          throw err
        })
        .finally(() => {
          refreshInFlight = null
        })
    }
    return refreshInFlight
  }

  async function restoreSession() {
    if (initialized.value) return
    try {
      await refreshAccessToken()
    } catch {
      // 로그인되어 있지 않음 - 로그인 페이지로 보내는 처리는 라우터 가드가 담당
    } finally {
      initialized.value = true
    }
  }

  // 로그인 상태 유지 체크박스의 마지막 선택(처음엔 유지)
  function getKeepLoggedIn(): boolean {
    return localStorage.getItem('keepLoggedIn') !== 'N'
  }

  function getSavedUsername(): string {
    return localStorage.getItem('savedUsername') ?? ''
  }

  return {
    accessToken,
    username,
    role,
    isLoggedIn,
    isAdmin,
    initialized,
    login,
    signup,
    logout,
    changePassword,
    clearSession,
    refreshAccessToken,
    restoreSession,
    getSavedUsername,
    getKeepLoggedIn
  }
})
