<script setup lang="ts">
import { useCapsLock } from '@/composables/useCapsLock'
import CapsLockNotice from '@/components/CapsLockNotice.vue'
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()

const username = ref('')
const password = ref('')
const rememberUsername = ref(false)
const keepLoggedIn = ref(true)
const errorMessage = ref('')
const loading = ref(false)

onMounted(() => {
  keepLoggedIn.value = authStore.getKeepLoggedIn()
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
    await authStore.login(username.value, password.value, rememberUsername.value, keepLoggedIn.value)
    router.push({ name: 'home' })
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '로그인 실패'
  } finally {
    loading.value = false
  }
}

const { capsLockOn } = useCapsLock()
</script>

<template>
  <div class="flex min-h-screen items-center justify-center">
    <div class="w-[340px] rounded-2xl border border-leaf-100 bg-white p-8 shadow-[0_8px_30px_rgba(85,120,50,0.10)]">
      <form @submit.prevent="handleLogin">
        <div class="mb-4 flex flex-col gap-1">
          <label for="username" class="text-sm font-medium text-gray-600">아이디</label>
          <input
            id="username"
            v-model="username"
            type="text"
            placeholder="아이디를 입력해주세요"
            autocomplete="username"
            class="rounded-lg border border-leaf-200 px-3 py-2.5 text-base transition-colors focus:border-leaf-400 focus:outline-none focus:ring-2 focus:ring-leaf-100"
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
            class="rounded-lg border border-leaf-200 px-3 py-2.5 text-base transition-colors focus:border-leaf-400 focus:outline-none focus:ring-2 focus:ring-leaf-100"
          />
          <CapsLockNotice :show="capsLockOn" />
        </div>
        <div class="mb-5 flex items-center gap-4 text-sm text-gray-600">
          <label for="keepLoggedIn" class="flex cursor-pointer items-center gap-2">
            <input id="keepLoggedIn" v-model="keepLoggedIn" type="checkbox" class="cursor-pointer accent-leaf-500" />
            로그인 상태 유지
          </label>
          <label for="rememberUsername" class="flex cursor-pointer items-center gap-2">
            <input id="rememberUsername" v-model="rememberUsername" type="checkbox" class="cursor-pointer accent-leaf-500" />
            아이디 저장
          </label>
        </div>
        <p
          v-if="errorMessage"
          class="mb-3 rounded-lg border border-red-200 bg-red-50 p-2 text-sm text-red-600"
        >
          {{ errorMessage }}
        </p>
        <button
          type="submit"
          :disabled="loading"
          class="w-full rounded-lg bg-leaf-300 font-medium py-3 text-base text-leaf-900 transition-colors hover:bg-leaf-400 disabled:cursor-not-allowed disabled:opacity-70"
        >
          {{ loading ? '로그인 중...' : '로그인' }}
        </button>
        <p class="mt-4 text-center text-sm text-gray-500">
          계정이 없으신가요?
          <RouterLink :to="{ name: 'signup' }" class="font-medium text-leaf-700 hover:underline">회원가입</RouterLink>
        </p>
      </form>
    </div>
  </div>
</template>
