<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()

const username = ref('')
const password = ref('')
const rememberUsername = ref(false)
const errorMessage = ref('')
const loading = ref(false)

onMounted(() => {
  const saved = authStore.getSavedUsername()
  if (saved) {
    username.value = saved
    rememberUsername.value = true
  }
})

async function handleLogin() {
  if (!username.value || !password.value) {
    errorMessage.value = '아이디와 비밀번호를 입력해주세요'
    return
  }
  loading.value = true
  errorMessage.value = ''
  try {
    await authStore.login(username.value, password.value, rememberUsername.value)
    router.push({ name: 'home' })
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '로그인 실패'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="flex min-h-screen items-center justify-center">
    <div class="w-[340px] rounded-lg bg-white p-8 shadow-[0_2px_12px_rgba(0,0,0,0.1)]">
      <h1 class="mb-6 text-center text-2xl font-semibold text-slate-700">We Notes</h1>
      <form @submit.prevent="handleLogin">
        <div class="mb-4 flex flex-col gap-1">
          <label for="username" class="text-sm font-medium text-gray-600">아이디</label>
          <input
            id="username"
            v-model="username"
            type="text"
            placeholder="아이디를 입력해주세요"
            autocomplete="username"
            class="rounded border border-gray-300 px-3 py-2.5 text-base transition-colors focus:border-blue-400 focus:outline-none"
          />
        </div>
        <div class="mb-4 flex flex-col gap-1">
          <label for="password" class="text-sm font-medium text-gray-600">비밀번호</label>
          <input
            id="password"
            v-model="password"
            type="password"
            placeholder="비밀번호를 입력해주세요"
            autocomplete="current-password"
            class="rounded border border-gray-300 px-3 py-2.5 text-base transition-colors focus:border-blue-400 focus:outline-none"
          />
        </div>
        <div class="mb-5 flex items-center gap-2 text-sm text-gray-600">
          <input id="rememberUsername" v-model="rememberUsername" type="checkbox" class="cursor-pointer" />
          <label for="rememberUsername" class="cursor-pointer">아이디 저장</label>
        </div>
        <p
          v-if="errorMessage"
          class="mb-3 rounded border border-red-200 bg-red-50 p-2 text-sm text-red-600"
        >
          {{ errorMessage }}
        </p>
        <button
          type="submit"
          :disabled="loading"
          class="w-full rounded bg-blue-500 py-3 text-base text-white transition-colors hover:bg-blue-600 disabled:cursor-not-allowed disabled:opacity-70"
        >
          {{ loading ? '로그인 중...' : '로그인' }}
        </button>
        <p class="mt-4 text-center text-sm text-gray-500">
          계정이 없으신가요?
          <RouterLink :to="{ name: 'signup' }" class="text-blue-500 hover:underline">회원가입</RouterLink>
        </p>
      </form>
    </div>
  </div>
</template>
