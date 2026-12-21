<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { adminApi, type AdminUser, type UserRole } from '@/api/admin'
import { useAuthStore } from '@/stores/auth'

const authStore = useAuthStore()

const users = ref<AdminUser[]>([])
const loading = ref(false)
const savingId = ref<number | null>(null)
const errorMessage = ref('')
// 확인 취소/실패 시 select가 화면에 남긴 선택값을 원래 권한으로 되돌리기 위해 표를 다시 그리는 키
const renderKey = ref(0)

const ROLE_OPTIONS: { value: UserRole; label: string }[] = [
  { value: 'USER', label: '일반 사용자' },
  { value: 'ADMIN', label: '관리자' }
]

async function loadUsers() {
  loading.value = true
  errorMessage.value = ''
  try {
    users.value = await adminApi.getUsers()
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '사용자 목록을 불러오지 못함'
  } finally {
    loading.value = false
  }
}

async function changeRole(user: AdminUser, role: UserRole) {
  if (user.role === role) return
  const label = ROLE_OPTIONS.find((o) => o.value === role)?.label ?? role
  if (!confirm(`${user.username} 계정의 권한을 '${label}'(으)로 변경할까요?`)) {
    renderKey.value++
    return
  }
  savingId.value = user.id
  errorMessage.value = ''
  try {
    const updated = await adminApi.changeRole(user.id, role)
    users.value = users.value.map((u) => (u.id === updated.id ? updated : u))
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '권한 변경 실패'
    renderKey.value++
  } finally {
    savingId.value = null
  }
}

function formatDate(value: string): string {
  return value ? value.slice(0, 10) : ''
}

onMounted(loadUsers)
</script>

<template>
  <div class="mx-auto max-w-[900px] px-4">
    <header class="flex items-center justify-between border-b border-leaf-200 py-4">
      <h1 class="text-[1.4rem] font-semibold text-leaf-800">사용자 관리</h1>
      <RouterLink
        :to="{ name: 'home' }"
        class="rounded-lg border border-leaf-200 bg-white px-3.5 py-1.5 text-sm text-gray-600 transition-colors hover:bg-leaf-100"
      >
        ← 메모로 돌아가기
      </RouterLink>
    </header>

    <main class="py-6">
      <p v-if="errorMessage" class="mb-3 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-600">
        {{ errorMessage }}
      </p>
      <p v-if="loading" class="py-8 text-center text-gray-400">불러오는 중...</p>
      <div v-else class="overflow-x-auto rounded-2xl border border-leaf-100 bg-white shadow-[0_1px_3px_rgba(85,120,50,0.06)]">
        <table class="w-full text-left text-sm">
          <thead class="bg-leaf-50 text-xs text-gray-500">
            <tr>
              <th class="px-4 py-3 font-medium">아이디</th>
              <th class="px-4 py-3 font-medium">이메일</th>
              <th class="px-4 py-3 font-medium">가입일</th>
              <th class="px-4 py-3 font-medium">권한</th>
            </tr>
          </thead>
          <tbody :key="renderKey">
            <tr v-for="user in users" :key="user.id" class="border-t border-leaf-100">
              <td class="px-4 py-3 font-medium text-gray-800">
                {{ user.username }}
                <span v-if="user.username === authStore.username" class="ml-1 text-xs text-leaf-700">(나)</span>
              </td>
              <td class="px-4 py-3 text-gray-600">{{ user.email ?? '-' }}</td>
              <td class="px-4 py-3 text-gray-500">{{ formatDate(user.createdAt) }}</td>
              <td class="px-4 py-3">
                <select
                  :value="user.role"
                  :disabled="user.username === authStore.username || savingId === user.id"
                  class="rounded-lg border border-leaf-200 px-2 py-1 text-sm focus:border-leaf-400 focus:outline-none disabled:bg-leaf-50 disabled:text-gray-400"
                  :title="user.username === authStore.username ? '본인 권한은 변경할 수 없음' : ''"
                  @change="changeRole(user, ($event.target as HTMLSelectElement).value as UserRole)"
                >
                  <option v-for="opt in ROLE_OPTIONS" :key="opt.value" :value="opt.value">{{ opt.label }}</option>
                </select>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </main>
  </div>
</template>
