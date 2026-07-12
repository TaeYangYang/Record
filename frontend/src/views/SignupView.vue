<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()

const username = ref('')
const password = ref('')
const passwordConfirm = ref('')
const email = ref('')
const errorMessage = ref('')
const loading = ref(false)

async function handleSignup() {
  if (!username.value || !password.value) {
    errorMessage.value = '아이디와 비밀번호를 입력해주세요'
    return
  }
  if (password.value.length < 6) {
    errorMessage.value = '비밀번호는 6자 이상이어야 합니다'
    return
  }
  if (password.value !== passwordConfirm.value) {
    errorMessage.value = '비밀번호가 일치하지 않습니다'
    return
  }
  loading.value = true
  errorMessage.value = ''
  try {
    await authStore.signup(username.value, password.value, email.value || undefined)
    router.push({ name: 'home' })
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '회원가입 실패'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="flex min-h-screen items-center justify-center">
    <div class="w-[340px] rounded-lg bg-white p-8 shadow-[0_2px_12px_rgba(0,0,0,0.1)]">
      <h1 class="mb-6 text-center text-2xl font-semibold text-slate-700">회원가입</h1>
      <form @submit.prevent="handleSignup">
        <div class="mb-4 flex flex-col gap-1">
          <label for="username" class="text-sm font-medium text-gray-600">아이디</label>
          <input
            id="username"
            v-model="username"
            type="text"
            placeholder="3자 이상 입력해주세요"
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
            placeholder="6자 이상 입력해주세요"
            autocomplete="new-password"
            class="rounded border border-gray-300 px-3 py-2.5 text-base transition-colors focus:border-blue-400 focus:outline-none"
          />
        </div>
        <div class="mb-4 flex flex-col gap-1">
          <label for="passwordConfirm" class="text-sm font-medium text-gray-600">비밀번호 확인</label>
          <input
            id="passwordConfirm"
            v-model="passwordConfirm"
            type="password"
            placeholder="비밀번호를 다시 입력해주세요"
            autocomplete="new-password"
            class="rounded border border-gray-300 px-3 py-2.5 text-base transition-colors focus:border-blue-400 focus:outline-none"
          />
        </div>
        <div class="mb-5 flex flex-col gap-1">
          <label for="email" class="text-sm font-medium text-gray-600">이메일 (선택)</label>
          <input
            id="email"
            v-model="email"
            type="email"
            placeholder="email@example.com"
            autocomplete="email"
            class="rounded border border-gray-300 px-3 py-2.5 text-base transition-colors focus:border-blue-400 focus:outline-none"
          />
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
          {{ loading ? '가입 중...' : '회원가입' }}
        </button>
        <p class="mt-4 text-center text-sm text-gray-500">
          이미 계정이 있으신가요?
          <RouterLink :to="{ name: 'login' }" class="text-blue-500 hover:underline">로그인</RouterLink>
        </p>
      </form>
    </div>
  </div>
</template>
