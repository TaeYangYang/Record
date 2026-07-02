import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { authApi } from '@/api/auth'

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string | null>(localStorage.getItem('token'))
  const username = ref<string | null>(localStorage.getItem('username'))
  const role = ref<string | null>(localStorage.getItem('role'))

  const isLoggedIn = computed(() => !!token.value)

  async function login(reqUsername: string, password: string, rememberUsername: boolean) {
    const data = await authApi.login(reqUsername, password)
    token.value = data.token
    username.value = data.username
    role.value = data.role
    localStorage.setItem('token', data.token)
    localStorage.setItem('username', data.username)
    localStorage.setItem('role', data.role)
    if (rememberUsername) {
      localStorage.setItem('savedUsername', reqUsername)
    } else {
      localStorage.removeItem('savedUsername')
    }
  }

  function logout() {
    token.value = null
    username.value = null
    role.value = null
    localStorage.removeItem('token')
    localStorage.removeItem('username')
    localStorage.removeItem('role')
  }

  function getSavedUsername(): string {
    return localStorage.getItem('savedUsername') ?? ''
  }

  return { token, username, role, isLoggedIn, login, logout, getSavedUsername }
})
