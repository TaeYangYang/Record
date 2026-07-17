<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { memoApi, type Memo, type MemoStatus, type MemoSummary, type MemoProgress } from '@/api/memo'

const router = useRouter()
const authStore = useAuthStore()

const STATUS_OPTIONS: { value: MemoStatus; label: string }[] = [
  { value: 'TODO', label: '할 일' },
  { value: 'IN_PROGRESS', label: '진행 중' },
  { value: 'DONE', label: '완료' }
]

const memos = ref<Memo[]>([])
const summary = ref<MemoSummary>({ total: 0, todo: 0, inProgress: 0, done: 0 })
const loading = ref(false)
const errorMessage = ref('')

const filterStatus = ref<MemoStatus | ''>('')
const keyword = ref('')

const showForm = ref(false)
const editingId = ref<number | null>(null)
const form = reactive({
  title: '',
  content: '',
  status: 'TODO' as MemoStatus,
  startDate: '' as string,
  endDate: '' as string
})
const saving = ref(false)

// 진행 기록 (타임라인)
const expandedId = ref<number | null>(null)
const progressMap = reactive<Record<number, MemoProgress[]>>({})
const progressLoading = ref(false)
const progressText = ref('')
const progressSaving = ref(false)

function statusLabel(status: MemoStatus): string {
  return STATUS_OPTIONS.find((o) => o.value === status)?.label ?? status
}

function formatDate(iso: string): string {
  const d = new Date(iso)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}.${pad(d.getMonth() + 1)}.${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

function formatDateRange(memo: Memo): string {
  if (!memo.startDate && !memo.endDate) return ''
  return `${memo.startDate ?? '?'} ~ ${memo.endDate ?? '?'}`
}

function badgeClass(status: MemoStatus): string {
  if (status === 'IN_PROGRESS') return 'bg-orange-100 text-orange-700'
  if (status === 'DONE') return 'bg-green-100 text-green-800'
  return 'bg-gray-100 text-gray-500'
}

function cardBorderClass(status: MemoStatus): string {
  if (status === 'IN_PROGRESS') return 'border-l-orange-400'
  if (status === 'DONE') return 'border-l-green-500'
  return 'border-l-gray-300'
}

async function loadAll() {
  loading.value = true
  errorMessage.value = ''
  try {
    const [list, sum] = await Promise.all([
      memoApi.list(filterStatus.value, keyword.value),
      memoApi.summary()
    ])
    memos.value = list
    summary.value = sum
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '목록을 불러오지 못함'
  } finally {
    loading.value = false
  }
}

function selectFilter(status: MemoStatus | '') {
  filterStatus.value = status
  loadAll()
}

function openCreate() {
  editingId.value = null
  form.title = ''
  form.content = ''
  form.status = 'TODO'
  form.startDate = ''
  form.endDate = ''
  showForm.value = true
}

function openEdit(memo: Memo) {
  editingId.value = memo.id
  form.title = memo.title
  form.content = memo.content ?? ''
  form.status = memo.status
  form.startDate = memo.startDate ?? ''
  form.endDate = memo.endDate ?? ''
  showForm.value = true
}

function closeForm() {
  showForm.value = false
  editingId.value = null
}

async function submitForm() {
  if (!form.title.trim()) {
    errorMessage.value = '제목을 입력해주세요'
    return
  }
  if (form.startDate && form.endDate && form.startDate > form.endDate) {
    errorMessage.value = '종료일은 시작일보다 빠를 수 없어요'
    return
  }
  saving.value = true
  errorMessage.value = ''
  try {
    const payload = {
      title: form.title.trim(),
      content: form.content,
      status: form.status,
      startDate: form.startDate || null,
      endDate: form.endDate || null
    }
    if (editingId.value === null) {
      await memoApi.create(payload)
    } else {
      await memoApi.update(editingId.value, payload)
    }
    closeForm()
    await loadAll()
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '저장 실패'
  } finally {
    saving.value = false
  }
}

async function changeStatus(memo: Memo, status: MemoStatus) {
  if (memo.status === status) return
  try {
    await memoApi.changeStatus(memo.id, status)
    await loadAll()
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '상태 변경 실패'
  }
}

async function removeMemo(memo: Memo) {
  if (!window.confirm(`"${memo.title}" 메모를 삭제할까요?`)) return
  try {
    await memoApi.remove(memo.id)
    await loadAll()
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '삭제 실패'
  }
}

async function toggleProgress(memo: Memo) {
  if (expandedId.value === memo.id) {
    expandedId.value = null
    return
  }
  expandedId.value = memo.id
  progressText.value = ''
  progressLoading.value = true
  try {
    progressMap[memo.id] = await memoApi.listProgress(memo.id)
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '진행 기록을 불러오지 못함'
  } finally {
    progressLoading.value = false
  }
}

async function submitProgress(memo: Memo) {
  if (!progressText.value.trim()) return
  progressSaving.value = true
  errorMessage.value = ''
  try {
    await memoApi.addProgress(memo.id, progressText.value.trim())
    progressText.value = ''
    progressMap[memo.id] = await memoApi.listProgress(memo.id)
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '진행 기록 추가 실패'
  } finally {
    progressSaving.value = false
  }
}

async function handleLogout() {
  await authStore.logout()
  router.push({ name: 'login' })
}

onMounted(loadAll)
</script>

<template>
  <div class="mx-auto max-w-[1200px] px-4">
    <header class="flex items-center justify-between border-b border-gray-200 bg-white py-4">
      <h1 class="text-[1.4rem] text-slate-700">Record</h1>
      <div class="flex items-center gap-3">
        <span class="font-medium text-gray-800">{{ authStore.username }}</span>
        <span class="rounded-xl bg-blue-50 px-2 py-0.5 text-xs font-medium text-blue-500">
          {{ authStore.role }}
        </span>
        <button
          class="rounded bg-red-500 px-3.5 py-1.5 text-sm text-white transition-colors hover:bg-red-600"
          @click="handleLogout"
        >
          로그아웃
        </button>
      </div>
    </header>

    <main class="py-6">
      <!-- 요약 타일 -->
      <section class="mb-6 grid grid-cols-2 gap-4 sm:grid-cols-4">
        <div class="flex flex-col gap-1 rounded-lg border border-gray-200 bg-white p-4">
          <span class="text-xs text-gray-400">전체</span>
          <span class="text-3xl font-bold text-slate-700">{{ summary.total }}</span>
        </div>
        <div class="flex flex-col gap-1 rounded-lg border border-gray-200 bg-white p-4">
          <span class="text-xs text-gray-400">할 일</span>
          <span class="text-3xl font-bold text-gray-500">{{ summary.todo }}</span>
        </div>
        <div class="flex flex-col gap-1 rounded-lg border border-gray-200 bg-white p-4">
          <span class="text-xs text-gray-400">진행 중</span>
          <span class="text-3xl font-bold text-orange-500">{{ summary.inProgress }}</span>
        </div>
        <div class="flex flex-col gap-1 rounded-lg border border-gray-200 bg-white p-4">
          <span class="text-xs text-gray-400">완료</span>
          <span class="text-3xl font-bold text-green-600">{{ summary.done }}</span>
        </div>
      </section>

      <!-- 툴바 -->
      <section class="mb-4 flex flex-wrap items-center gap-3">
        <div class="flex gap-1.5">
          <button
            class="rounded border px-3 py-1.5 text-sm"
            :class="filterStatus === '' ? 'border-blue-500 bg-blue-500 text-white' : 'border-gray-300 bg-white text-gray-600'"
            @click="selectFilter('')"
          >
            전체
          </button>
          <button
            v-for="opt in STATUS_OPTIONS"
            :key="opt.value"
            class="rounded border px-3 py-1.5 text-sm"
            :class="filterStatus === opt.value ? 'border-blue-500 bg-blue-500 text-white' : 'border-gray-300 bg-white text-gray-600'"
            @click="selectFilter(opt.value)"
          >
            {{ opt.label }}
          </button>
        </div>
        <div class="ml-auto flex gap-1.5">
          <input
            v-model="keyword"
            type="text"
            placeholder="제목·내용 검색"
            class="rounded border border-gray-300 px-2.5 py-1.5 text-sm focus:border-blue-400 focus:outline-none"
            @keyup.enter="loadAll"
          />
          <button
            class="rounded border border-gray-300 bg-white px-3 py-1.5 text-sm text-gray-600"
            @click="loadAll"
          >
            검색
          </button>
        </div>
        <button
          class="rounded bg-green-600 px-3.5 py-1.5 text-sm text-white transition-colors hover:bg-green-700"
          @click="openCreate"
        >
          + 새 메모
        </button>
      </section>

      <p
        v-if="errorMessage"
        class="mb-3 rounded border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-600"
      >
        {{ errorMessage }}
      </p>

      <!-- 생성/수정 폼 -->
      <section v-if="showForm" class="mb-6 rounded-lg border border-gray-200 bg-white p-5">
        <h2 class="mb-4 text-lg text-slate-700">{{ editingId === null ? '새 메모' : '메모 수정' }}</h2>
        <div class="mb-3.5 flex flex-col gap-1">
          <label class="text-xs font-medium text-gray-600">제목</label>
          <input
            v-model="form.title"
            type="text"
            placeholder="제목"
            maxlength="200"
            class="rounded border border-gray-300 px-3 py-2.5 text-[0.95rem] focus:border-blue-400 focus:outline-none"
          />
        </div>
        <div class="mb-3.5 flex flex-col gap-1">
          <label class="text-xs font-medium text-gray-600">내용</label>
          <textarea
            v-model="form.content"
            rows="4"
            placeholder="내용을 입력해주세요"
            class="rounded border border-gray-300 px-3 py-2.5 text-[0.95rem] focus:border-blue-400 focus:outline-none"
          ></textarea>
        </div>
        <div class="mb-3.5 flex flex-col gap-1">
          <label class="text-xs font-medium text-gray-600">진행상태</label>
          <select
            v-model="form.status"
            class="rounded border border-gray-300 px-3 py-2.5 text-[0.95rem] focus:border-blue-400 focus:outline-none"
          >
            <option v-for="opt in STATUS_OPTIONS" :key="opt.value" :value="opt.value">
              {{ opt.label }}
            </option>
          </select>
        </div>
        <div class="mb-3.5 flex gap-3">
          <div class="flex flex-1 flex-col gap-1">
            <label class="text-xs font-medium text-gray-600">시작일 (선택)</label>
            <input
              v-model="form.startDate"
              type="date"
              class="rounded border border-gray-300 px-3 py-2.5 text-[0.95rem] focus:border-blue-400 focus:outline-none"
            />
          </div>
          <div class="flex flex-1 flex-col gap-1">
            <label class="text-xs font-medium text-gray-600">종료일 (선택)</label>
            <input
              v-model="form.endDate"
              type="date"
              :min="form.startDate || undefined"
              class="rounded border border-gray-300 px-3 py-2.5 text-[0.95rem] focus:border-blue-400 focus:outline-none"
            />
          </div>
        </div>
        <div class="flex justify-end gap-2">
          <button class="rounded bg-gray-100 px-4 py-2 text-gray-600" @click="closeForm">취소</button>
          <button
            class="rounded bg-blue-500 px-5 py-2 text-white disabled:cursor-not-allowed disabled:opacity-70"
            :disabled="saving"
            @click="submitForm"
          >
            {{ saving ? '저장 중...' : '저장' }}
          </button>
        </div>
      </section>

      <!-- 목록 -->
      <section class="flex flex-col gap-3">
        <p v-if="loading" class="py-8 text-center text-gray-400">불러오는 중...</p>
        <p v-else-if="memos.length === 0" class="py-8 text-center text-gray-400">
          메모 없음. 새 메모를 추가해주세요
        </p>
        <article
          v-for="memo in memos"
          :key="memo.id"
          class="rounded-lg border border-gray-200 border-l-4 bg-white px-5 py-4"
          :class="cardBorderClass(memo.status)"
        >
          <div class="mb-2 flex items-center gap-2.5">
            <span class="rounded-[10px] px-2 py-0.5 text-[0.72rem] font-semibold" :class="badgeClass(memo.status)">
              {{ statusLabel(memo.status) }}
            </span>
            <h3 class="text-[1.05rem]" :class="memo.status === 'DONE' ? 'text-gray-400 line-through' : 'text-slate-700'">
              {{ memo.title }}
            </h3>
          </div>
          <p v-if="memo.content" class="mb-3 whitespace-pre-wrap text-sm text-gray-600">{{ memo.content }}</p>
          <p v-if="formatDateRange(memo)" class="mb-2 text-[0.78rem] text-gray-500">
            {{ formatDateRange(memo) }}
          </p>
          <div class="flex flex-wrap items-center justify-between gap-2">
            <span class="text-[0.78rem] text-gray-400">{{ formatDate(memo.updatedAt) }}</span>
            <div class="flex items-center gap-1.5">
              <select
                :value="memo.status"
                class="rounded border border-gray-300 px-2 py-1 text-xs"
                @change="changeStatus(memo, ($event.target as HTMLSelectElement).value as MemoStatus)"
              >
                <option v-for="opt in STATUS_OPTIONS" :key="opt.value" :value="opt.value">
                  {{ opt.label }}
                </option>
              </select>
              <button
                class="rounded px-3 py-1 text-xs"
                :class="expandedId === memo.id ? 'bg-blue-100 text-blue-700' : 'bg-gray-100 text-gray-600'"
                @click="toggleProgress(memo)"
              >
                진행 기록
              </button>
              <button class="rounded bg-gray-100 px-3 py-1 text-xs text-gray-600" @click="openEdit(memo)">수정</button>
              <button class="rounded bg-red-50 px-3 py-1 text-xs text-red-600" @click="removeMemo(memo)">삭제</button>
            </div>
          </div>

          <!-- 진행 기록 타임라인 -->
          <div v-if="expandedId === memo.id" class="mt-3 border-t border-gray-100 pt-3">
            <div class="mb-3 flex gap-1.5">
              <input
                v-model="progressText"
                type="text"
                placeholder="진행 상황을 기록해주세요 (예: 초안 작성 완료)"
                maxlength="1000"
                class="flex-1 rounded border border-gray-300 px-2.5 py-1.5 text-sm focus:border-blue-400 focus:outline-none"
                @keyup.enter="submitProgress(memo)"
              />
              <button
                class="rounded bg-blue-500 px-3 py-1.5 text-sm text-white disabled:cursor-not-allowed disabled:opacity-70"
                :disabled="progressSaving"
                @click="submitProgress(memo)"
              >
                {{ progressSaving ? '기록 중...' : '기록' }}
              </button>
            </div>
            <p v-if="progressLoading" class="py-2 text-center text-xs text-gray-400">불러오는 중...</p>
            <p
              v-else-if="!progressMap[memo.id] || progressMap[memo.id].length === 0"
              class="py-2 text-center text-xs text-gray-400"
            >
              아직 진행 기록 없음
            </p>
            <ul v-else class="flex flex-col gap-2">
              <li v-for="p in progressMap[memo.id]" :key="p.id" class="flex gap-2.5">
                <span class="mt-1.5 h-2 w-2 shrink-0 rounded-full bg-blue-400"></span>
                <div>
                  <p class="whitespace-pre-wrap text-sm text-gray-700">{{ p.content }}</p>
                  <span class="text-[0.72rem] text-gray-400">{{ formatDate(p.createdAt) }}</span>
                </div>
              </li>
            </ul>
          </div>
        </article>
      </section>
    </main>
  </div>
</template>
