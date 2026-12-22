<script setup lang="ts">
import { useCapsLock } from '@/composables/useCapsLock'
import CapsLockNotice from '@/components/CapsLockNotice.vue'
import { ref } from 'vue'
import { useAuthStore } from '@/stores/auth'

const authStore = useAuthStore()

const currentPassword = ref('')
const newPassword = ref('')
const newPasswordConfirm = ref('')
const errorMessage = ref('')
const successMessage = ref('')
const loading = ref(false)

const inputClass =
  'rounded-lg border border-leaf-200 px-3 py-2.5 text-base transition-colors focus:border-leaf-400 focus:outline-none focus:ring-2 focus:ring-leaf-100'

async function handleSubmit() {
  errorMessage.value = ''
  successMessage.value = ''
  if (!currentPassword.value || !newPassword.value) {
    errorMessage.value = '현재 비밀번호와 새 비밀번호를 입력해주세요'
    return
  }
  if (newPassword.value.length < 6) {
    errorMessage.value = '새 비밀번호는 6자 이상이어야 함'
    return
  }
  if (newPassword.value !== newPasswordConfirm.value) {
    errorMessage.value = '새 비밀번호가 일치하지 않음'
    return
  }
  loading.value = true
  try {
    await authStore.changePassword(currentPassword.value, newPassword.value)
    currentPassword.value = ''
    newPassword.value = ''
    newPasswordConfirm.value = ''
    successMessage.value = '비밀번호가 변경됨. 다른 기기에서는 다시 로그인해야 합니다'
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '비밀번호 변경 실패'
  } finally {
    loading.value = false
  }
}

const { capsLockOn } = useCapsLock()
</script>

<template>
  <div class="flex min-h-screen items-center justify-center px-4">
    <div class="w-[360px] rounded-2xl border border-leaf-100 bg-white p-8 shadow-[0_8px_30px_rgba(85,120,50,0.10)]">
      <h1 class="mb-6 text-center text-xl font-semibold text-leaf-800">비밀번호 변경</h1>
      <form @submit.prevent="handleSubmit">
        <div class="mb-4 flex flex-col gap-1">
          <label for="currentPassword" class="text-sm font-medium text-gray-600">현재 비밀번호</label>
          <input id="currentPassword" v-model="currentPassword" type="password" autocomplete="current-password" :class="inputClass" />
        </div>
        <div class="mb-4 flex flex-col gap-1">
          <label for="newPassword" class="text-sm font-medium text-gray-600">새 비밀번호</label>
          <input
            id="newPassword"
            v-model="newPassword"
            type="password"
            placeholder="6자 이상 입력해주세요"
            autocomplete="new-password"
            :class="inputClass"
          />
        </div>
        <div class="mb-5 flex flex-col gap-1">
          <label for="newPasswordConfirm" class="text-sm font-medium text-gray-600">새 비밀번호 확인</label>
          <input id="newPasswordConfirm" v-model="newPasswordConfirm" type="password" autocomplete="new-password" :class="inputClass" />
          <CapsLockNotice :show="capsLockOn" />
        </div>
        <p v-if="errorMessage" class="mb-3 rounded-lg border border-red-200 bg-red-50 p-2 text-sm text-red-600">
          {{ errorMessage }}
        </p>
        <p v-if="successMessage" class="mb-3 rounded-lg border border-leaf-200 bg-leaf-50 p-2 text-sm text-leaf-800">
          {{ successMessage }}
        </p>
        <button
          type="submit"
          :disabled="loading"
          class="w-full rounded-lg bg-leaf-300 py-3 text-base font-medium text-leaf-900 transition-colors hover:bg-leaf-400 disabled:cursor-not-allowed disabled:opacity-70"
        >
          {{ loading ? '변경 중...' : '변경' }}
        </button>
        <p class="mt-4 text-center text-sm">
          <RouterLink :to="{ name: 'home' }" class="font-medium text-leaf-700 hover:underline">← 메모로 돌아가기</RouterLink>
        </p>
      </form>
    </div>
  </div>
</template>
