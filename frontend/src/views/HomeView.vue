<script setup lang="ts">
import { ref, reactive, computed, onMounted, watch } from 'vue'
import draggable from 'vuedraggable'
import { canInstall, promptInstall } from '@/pwa'
import MemoEditor from '@/components/MemoEditor.vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { memoApi, type Memo, type MemoStatus, type MemoSummary, type MemoProgress } from '@/api/memo'
import { projectApi, type Project } from '@/api/project'

const router = useRouter()
const authStore = useAuthStore()

const STATUS_OPTIONS: { value: MemoStatus; label: string }[] = [
  { value: 'TODO', label: '할 일' },
  { value: 'IN_PROGRESS', label: '진행 중' },
  { value: 'DONE', label: '완료' }
]

const PROJECT_COLORS = ['#ef4444', '#f97316', '#eab308', '#22c55e', '#06b6d4', '#3b82f6', '#8b5cf6', '#ec4899']
const HEX_COLOR = /^#[0-9a-fA-F]{6}$/

const memos = ref<Memo[]>([])
const summary = ref<MemoSummary>({ total: 0, todo: 0, inProgress: 0, done: 0 })
const loading = ref(false)
const errorMessage = ref('')

// 보기 방식: 목록 / 포스트잇 (브라우저에 기억)
type ViewMode = 'list' | 'board'
const viewMode = ref<ViewMode>(localStorage.getItem('memoViewMode') === 'board' ? 'board' : 'list')
watch(viewMode, (mode) => localStorage.setItem('memoViewMode', mode))

// 정렬 기준: 직접 정렬(끌어서 이동) / 등록일 / 마감일 / 진행상태 (브라우저에 기억)
type SortMode = 'manual' | 'created' | 'due' | 'status'
const SORT_OPTIONS: { value: SortMode; label: string }[] = [
  { value: 'manual', label: '직접 정렬' },
  { value: 'created', label: '등록일 최신순' },
  { value: 'due', label: '마감일 빠른순' },
  { value: 'status', label: '진행상태순' }
]
const savedSort = localStorage.getItem('memoSortMode')
const sortMode = ref<SortMode>(SORT_OPTIONS.some((o) => o.value === savedSort) ? (savedSort as SortMode) : 'manual')
watch(sortMode, (mode) => localStorage.setItem('memoSortMode', mode))

const STATUS_RANK: Record<MemoStatus, number> = { TODO: 0, IN_PROGRESS: 1, DONE: 2 }

// 직접 정렬일 때는 원본 배열을 그대로 넘겨 드래그 결과가 반영되게 하고, 그 외에는 정렬한 복사본을 보여준다(드래그 비활성)
const displayMemos = computed<Memo[]>(() => {
  if (sortMode.value === 'manual') return memos.value
  const list = memos.value.slice()
  if (sortMode.value === 'created') {
    list.sort((a, b) => b.createdAt.localeCompare(a.createdAt) || b.id - a.id)
  } else if (sortMode.value === 'due') {
    // 마감일 없는 메모는 뒤로
    list.sort((a, b) => {
      if (a.endDate && b.endDate) return a.endDate.localeCompare(b.endDate) || b.id - a.id
      if (a.endDate) return -1
      if (b.endDate) return 1
      return b.createdAt.localeCompare(a.createdAt)
    })
  } else {
    list.sort((a, b) => STATUS_RANK[a.status] - STATUS_RANK[b.status] || b.createdAt.localeCompare(a.createdAt))
  }
  return list
})

const filterStatus = ref<MemoStatus | ''>('')
const keyword = ref('')

// 프로젝트 (대분류)
const projects = ref<Project[]>([])
const projectFilter = ref<'all' | 'unassigned' | number>('all')
const showProjectManager = ref(false)
const newProject = reactive({ name: '', color: null as string | null })
const projectSaving = ref(false)
const projectEdits = reactive<Record<number, { name: string; color: string | null }>>({})
const projectEditSaving = ref<number | null>(null)

const projectRows = computed(() =>
  projects.value.map((project) => ({
    project,
    draft: projectEdits[project.id] ?? { name: project.name, color: project.color }
  }))
)

const showForm = ref(false)
const editingId = ref<number | null>(null)
const form = reactive({
  title: '',
  content: '',
  status: 'TODO' as MemoStatus,
  startDate: '' as string,
  endDate: '' as string,
  projectId: null as number | null
})
const saving = ref(false)

// AI 정리: 대충 적은 내용을 정리해 폼에 채워 넣는다(저장은 사용자가 확인 후)
const aiText = ref('')
const aiLoading = ref(false)

async function fillWithAi() {
  if (!aiText.value.trim()) {
    errorMessage.value = '정리할 내용을 입력해주세요'
    return
  }
  aiLoading.value = true
  errorMessage.value = ''
  try {
    const draft = await memoApi.aiDraft(aiText.value.trim())
    form.title = draft.title
    form.content = draft.content
    form.status = draft.status
    form.startDate = draft.startDate ?? ''
    form.endDate = draft.endDate ?? ''
    if (draft.projectId !== null) form.projectId = draft.projectId
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? 'AI 정리 실패'
  } finally {
    aiLoading.value = false
  }
}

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
  if (status === 'DONE') return 'bg-leaf-100 text-leaf-800'
  return 'bg-gray-100 text-gray-500'
}

function cardBorderClass(status: MemoStatus): string {
  if (status === 'IN_PROGRESS') return 'border-l-orange-400'
  if (status === 'DONE') return 'border-l-leaf-400'
  return 'border-l-gray-300'
}

function tintColor(color: string | null): string {
  return color && HEX_COLOR.test(color) ? `${color}1f` : '#f7fbf1'
}

// 포스트잇 배경: 프로젝트 색을 옅게 깐 색, 미분류는 연한 연두
function noteColor(color: string | null): string {
  if (!color || !HEX_COLOR.test(color)) return '#eef6e2'
  const r = parseInt(color.slice(1, 3), 16)
  const g = parseInt(color.slice(3, 5), 16)
  const b = parseInt(color.slice(5, 7), 16)
  const mix = (c: number) => Math.round(c * 0.2 + 255 * 0.8)
  return `rgb(${mix(r)}, ${mix(g)}, ${mix(b)})`
}

// 포스트잇을 붙여 놓은 느낌이 나도록 살짝씩 기울임
function noteTilt(index: number): string {
  const tilts = ['-rotate-1', 'rotate-[0.6deg]', 'rotate-0', 'rotate-1', '-rotate-[0.6deg]']
  return tilts[index % tilts.length]
}

function dotColor(color: string | null): string {
  return color && HEX_COLOR.test(color) ? color : '#9ca3af'
}

function togglePaletteColor(target: { color: string | null }, color: string) {
  target.color = target.color === color ? null : color
}

function syncProjectEdits() {
  const validIds = new Set(projects.value.map((p) => p.id))
  for (const key of Object.keys(projectEdits)) {
    if (!validIds.has(Number(key))) delete projectEdits[Number(key)]
  }
  for (const p of projects.value) {
    projectEdits[p.id] = { name: p.name, color: p.color }
  }
}

async function loadProjects() {
  try {
    projects.value = await projectApi.list()
    syncProjectEdits()
    // 삭제된 프로젝트가 현재 필터로 남아 있으면 전체로 되돌림
    if (typeof projectFilter.value === 'number' && !projects.value.some((p) => p.id === projectFilter.value)) {
      projectFilter.value = 'all'
    }
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '프로젝트 목록을 불러오지 못함'
  }
}

async function loadAll() {
  loading.value = true
  errorMessage.value = ''
  try {
    const projectParam = projectFilter.value === 'all' ? undefined : projectFilter.value
    const [list, sum] = await Promise.all([
      memoApi.list(filterStatus.value, keyword.value, projectParam),
      memoApi.summary()
    ])
    memos.value = list
    lastOrder = list.map((m) => m.id).join(',')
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

function selectProjectFilter(value: 'all' | 'unassigned' | number) {
  projectFilter.value = value
  loadAll()
}

function openCreate() {
  editingId.value = null
  aiText.value = ''
  form.title = ''
  form.content = ''
  form.status = 'TODO'
  form.startDate = ''
  form.endDate = ''
  // 현재 선택된 프로젝트 필터가 있으면 그 프로젝트를 기본값으로, 아니면 미분류
  form.projectId = typeof projectFilter.value === 'number' ? projectFilter.value : null
  showForm.value = true
}

function openEdit(memo: Memo) {
  editingId.value = memo.id
  form.title = memo.title
  form.content = memo.content ?? ''
  form.status = memo.status
  form.startDate = memo.startDate ?? ''
  form.endDate = memo.endDate ?? ''
  form.projectId = memo.projectId
  // 위쪽 새 메모 폼은 닫고, 해당 메모 카드 안에서 바로 수정
  showForm.value = false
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
      endDate: form.endDate || null,
      projectId: form.projectId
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

async function createProject() {
  if (!newProject.name.trim()) {
    errorMessage.value = '프로젝트 이름을 입력해주세요'
    return
  }
  projectSaving.value = true
  errorMessage.value = ''
  try {
    await projectApi.create({ name: newProject.name.trim(), color: newProject.color })
    newProject.name = ''
    newProject.color = null
    await loadProjects()
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '프로젝트 생성 실패'
  } finally {
    projectSaving.value = false
  }
}

async function saveProject(project: Project, draft: { name: string; color: string | null }) {
  if (!draft.name.trim()) {
    errorMessage.value = '프로젝트 이름을 입력해주세요'
    return
  }
  projectEditSaving.value = project.id
  errorMessage.value = ''
  try {
    await projectApi.update(project.id, { name: draft.name.trim(), color: draft.color })
    await loadProjects()
    await loadAll()
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '프로젝트 수정 실패'
  } finally {
    projectEditSaving.value = null
  }
}

async function removeProject(project: Project) {
  if (!window.confirm(`"${project.name}" 프로젝트를 삭제할까요?\n이 프로젝트의 메모는 미분류로 이동합니다.`)) return
  errorMessage.value = ''
  try {
    await projectApi.remove(project.id)
    if (projectFilter.value === project.id) projectFilter.value = 'all'
    if (form.projectId === project.id) form.projectId = null
    await Promise.all([loadProjects(), loadAll()])
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '프로젝트 삭제 실패'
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

// 포스트잇 크기: 오른쪽 아래 모서리를 끌어 조절하고, 손을 떼면 서버에 저장
const NOTE_MIN_W = 180
const NOTE_MIN_H = 170
const NOTE_MAX = 1200
const NOTE_DEFAULT_W = 280

// 진행 기록을 펼치거나 수정 중일 때는 내용이 잘리지 않게 높이를 고정하지 않는다
function isNoteOpen(memo: Memo): boolean {
  return expandedId.value === memo.id || editingId.value === memo.id
}

function noteStyle(memo: Memo): Record<string, string> {
  const style: Record<string, string> = {
    backgroundColor: noteColor(memo.projectColor),
    width: (memo.noteWidth ?? NOTE_DEFAULT_W) + 'px'
  }
  if (memo.noteHeight && !isNoteOpen(memo)) style.height = memo.noteHeight + 'px'
  return style
}

function contentClamp(memo: Memo): string {
  if (viewMode.value !== 'board' || isNoteOpen(memo)) return ''
  // 높이를 직접 정한 포스트잇은 넘치는 내용을 스크롤로 보여준다
  if (memo.noteHeight) return 'min-h-0 flex-1 overflow-y-auto'
  return 'line-clamp-6'
}

const resizingId = ref<number | null>(null)

function startResize(memo: Memo, event: PointerEvent) {
  const handle = event.currentTarget as HTMLElement
  const note = handle.closest('article') as HTMLElement | null
  if (!note) return
  event.preventDefault()
  const startX = event.clientX
  const startY = event.clientY
  const startW = note.offsetWidth
  const startH = note.offsetHeight
  const prevW = memo.noteWidth
  const prevH = memo.noteHeight
  // 화면(목록 영역) 폭보다 넓어지지 않게 제한
  const container = note.parentElement
  const maxW = Math.min(NOTE_MAX, container ? container.clientWidth : NOTE_MAX)
  resizingId.value = memo.id
  handle.setPointerCapture(event.pointerId)

  const onMove = (e: PointerEvent) => {
    memo.noteWidth = Math.round(Math.min(maxW, Math.max(NOTE_MIN_W, startW + e.clientX - startX)))
    memo.noteHeight = Math.round(Math.min(NOTE_MAX, Math.max(NOTE_MIN_H, startH + e.clientY - startY)))
  }
  const onUp = async () => {
    handle.removeEventListener('pointermove', onMove)
    handle.removeEventListener('pointerup', onUp)
    handle.removeEventListener('pointercancel', onUp)
    resizingId.value = null
    if (memo.noteWidth === prevW && memo.noteHeight === prevH) return
    if (memo.noteWidth == null || memo.noteHeight == null) return
    try {
      await memoApi.changeSize(memo.id, memo.noteWidth, memo.noteHeight)
    } catch (e: any) {
      memo.noteWidth = prevW
      memo.noteHeight = prevH
      errorMessage.value = e.response?.data?.message ?? '크기 변경 실패'
    }
  }
  handle.addEventListener('pointermove', onMove)
  handle.addEventListener('pointerup', onUp)
  handle.addEventListener('pointercancel', onUp)
}

// 진행 기록 수정/삭제
const editingProgressId = ref<number | null>(null)
const editingProgressText = ref('')

function startEditProgress(p: MemoProgress) {
  editingProgressId.value = p.id
  editingProgressText.value = p.content
}

async function saveProgress(memo: Memo, p: MemoProgress) {
  const text = editingProgressText.value.trim()
  if (!text) {
    errorMessage.value = '진행 기록 내용을 입력해주세요'
    return
  }
  errorMessage.value = ''
  try {
    await memoApi.updateProgress(memo.id, p.id, text)
    editingProgressId.value = null
    progressMap[memo.id] = await memoApi.listProgress(memo.id)
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '진행 기록 수정 실패'
  }
}

async function removeProgress(memo: Memo, p: MemoProgress) {
  if (!window.confirm('이 진행 기록을 삭제할까요?')) return
  errorMessage.value = ''
  try {
    await memoApi.removeProgress(memo.id, p.id)
    progressMap[memo.id] = await memoApi.listProgress(memo.id)
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '진행 기록 삭제 실패'
  }
}

// 드래그로 순서를 바꾼 뒤 화면에 보이는 순서를 서버에 저장
let lastOrder = ''
async function onReorder() {
  const ids = memos.value.map((m) => m.id)
  const key = ids.join(',')
  if (key === lastOrder) return
  try {
    await memoApi.reorder(ids)
    lastOrder = key
  } catch (e: any) {
    errorMessage.value = e.response?.data?.message ?? '순서 변경 실패'
    await loadAll()
  }
}

async function handleLogout() {
  await authStore.logout()
  router.push({ name: 'login' })
}

onMounted(async () => {
  await Promise.all([loadProjects(), loadAll()])
})
</script>

<template>
  <div class="mx-auto max-w-[1200px] px-4">
    <header class="flex items-center justify-between border-b border-leaf-200 py-4">
      <h1 class="text-[1.4rem] font-semibold text-leaf-800">We Notes</h1>
      <div class="flex items-center gap-3">
        <span class="font-medium text-gray-800">{{ authStore.username }}</span>
        <span class="rounded-xl bg-leaf-100 px-2 py-0.5 text-xs font-medium text-leaf-700">
          {{ authStore.role }}
        </span>
        <button
          v-if="canInstall"
          class="rounded-lg bg-leaf-300 px-3.5 py-1.5 text-sm font-medium text-leaf-900 transition-colors hover:bg-leaf-400"
          @click="promptInstall"
        >
          앱 설치
        </button>
        <RouterLink
          v-if="authStore.isAdmin"
          :to="{ name: 'admin-users' }"
          class="rounded-lg border border-leaf-200 bg-white px-3.5 py-1.5 text-sm text-gray-600 transition-colors hover:bg-leaf-100"
        >
          사용자 관리
        </RouterLink>
        <RouterLink
          :to="{ name: 'password' }"
          class="rounded-lg border border-leaf-200 bg-white px-3.5 py-1.5 text-sm text-gray-600 transition-colors hover:bg-leaf-100"
        >
          비밀번호 변경
        </RouterLink>
        <button
          class="rounded-lg border border-leaf-200 bg-white px-3.5 py-1.5 text-sm text-gray-600 transition-colors hover:bg-leaf-100"
          @click="handleLogout"
        >
          로그아웃
        </button>
      </div>
    </header>

    <main class="py-6">
      <!-- 요약 타일 -->
      <section class="mb-6 grid grid-cols-2 gap-4 sm:grid-cols-4">
        <div class="flex flex-col gap-1 rounded-2xl border border-leaf-100 bg-white shadow-[0_1px_3px_rgba(85,120,50,0.06)] p-4">
          <span class="text-xs text-gray-400">전체</span>
          <span class="text-3xl font-bold text-leaf-800">{{ summary.total }}</span>
        </div>
        <div class="flex flex-col gap-1 rounded-2xl border border-leaf-100 bg-white shadow-[0_1px_3px_rgba(85,120,50,0.06)] p-4">
          <span class="text-xs text-gray-400">할 일</span>
          <span class="text-3xl font-bold text-gray-500">{{ summary.todo }}</span>
        </div>
        <div class="flex flex-col gap-1 rounded-2xl border border-leaf-100 bg-white shadow-[0_1px_3px_rgba(85,120,50,0.06)] p-4">
          <span class="text-xs text-gray-400">진행 중</span>
          <span class="text-3xl font-bold text-orange-500">{{ summary.inProgress }}</span>
        </div>
        <div class="flex flex-col gap-1 rounded-2xl border border-leaf-100 bg-white shadow-[0_1px_3px_rgba(85,120,50,0.06)] p-4">
          <span class="text-xs text-gray-400">완료</span>
          <span class="text-3xl font-bold text-leaf-600">{{ summary.done }}</span>
        </div>
      </section>

      <!-- 프로젝트 필터 -->
      <section class="mb-4 flex flex-wrap items-center gap-2 rounded-2xl border border-leaf-100 bg-white shadow-[0_1px_3px_rgba(85,120,50,0.06)] px-4 py-3">
        <span class="mr-1 text-xs font-semibold text-gray-400">프로젝트</span>
        <div class="flex flex-wrap gap-1.5">
          <button
            class="rounded-lg border px-3 py-1.5 text-sm"
            :class="projectFilter === 'all' ? 'border-leaf-300 bg-leaf-200 font-medium text-leaf-900' : 'border-leaf-200 bg-white text-gray-600 hover:bg-leaf-50'"
            @click="selectProjectFilter('all')"
          >
            전체
          </button>
          <button
            class="rounded-lg border px-3 py-1.5 text-sm"
            :class="projectFilter === 'unassigned' ? 'border-leaf-300 bg-leaf-200 font-medium text-leaf-900' : 'border-leaf-200 bg-white text-gray-600 hover:bg-leaf-50'"
            @click="selectProjectFilter('unassigned')"
          >
            미분류
          </button>
          <button
            v-for="p in projects"
            :key="p.id"
            class="inline-flex items-center gap-1.5 rounded-lg border px-3 py-1.5 text-sm"
            :class="projectFilter === p.id ? 'border-leaf-300 bg-leaf-200 font-medium text-leaf-900' : 'border-leaf-200 bg-white text-gray-600 hover:bg-leaf-50'"
            @click="selectProjectFilter(p.id)"
          >
            <span class="h-2 w-2 rounded-full" :style="{ backgroundColor: dotColor(p.color) }"></span>
            {{ p.name }}
          </button>
        </div>
        <button
          class="ml-auto rounded-lg border border-leaf-200 bg-white px-3 py-1.5 text-sm text-gray-600 transition-colors hover:bg-leaf-50"
          @click="showProjectManager = !showProjectManager"
        >
          {{ showProjectManager ? '프로젝트 관리 닫기' : '프로젝트 관리' }}
        </button>
      </section>

      <!-- 프로젝트 관리 (생성 / 이름·색상 수정 / 삭제) -->
      <section v-if="showProjectManager" class="mb-4 rounded-2xl border border-leaf-100 bg-white shadow-[0_1px_3px_rgba(85,120,50,0.06)] p-5">
        <h2 class="mb-1 text-base text-slate-700">프로젝트 관리</h2>
        <p class="mb-4 text-xs text-gray-400">프로젝트를 삭제해도 메모는 사라지지 않고 미분류로 이동합니다.</p>

        <div class="mb-4 flex flex-wrap items-center gap-2 rounded-lg border border-leaf-100 bg-leaf-50 p-3">
          <input
            v-model="newProject.name"
            type="text"
            placeholder="새 프로젝트 이름"
            maxlength="50"
            class="w-56 rounded-lg border border-leaf-200 px-2.5 py-1.5 text-sm focus:border-leaf-400 focus:outline-none focus:ring-2 focus:ring-leaf-100"
            @keyup.enter="createProject"
          />
          <div class="flex items-center gap-1.5">
            <button
              type="button"
              class="rounded-full border px-2 py-0.5 text-[0.68rem]"
              :class="newProject.color === null ? 'border-slate-600 text-slate-700' : 'border-leaf-200 text-gray-400'"
              @click="newProject.color = null"
            >
              색상 없음
            </button>
            <button
              v-for="c in PROJECT_COLORS"
              :key="c"
              type="button"
              class="h-5 w-5 rounded-full border-2 transition-transform"
              :class="newProject.color === c ? 'scale-110 border-slate-600' : 'border-transparent'"
              :style="{ backgroundColor: c }"
              :title="c"
              @click="togglePaletteColor(newProject, c)"
            ></button>
          </div>
          <button
            class="ml-auto rounded-lg bg-leaf-300 font-medium px-3.5 py-1.5 text-sm text-leaf-900 transition-colors hover:bg-leaf-400 disabled:cursor-not-allowed disabled:opacity-70"
            :disabled="projectSaving"
            @click="createProject"
          >
            {{ projectSaving ? '추가 중...' : '+ 프로젝트 추가' }}
          </button>
        </div>

        <p v-if="projectRows.length === 0" class="py-2 text-center text-xs text-gray-400">
          아직 프로젝트가 없음. 첫 프로젝트를 추가해보세요
        </p>
        <ul v-else class="flex flex-col gap-2">
          <li
            v-for="row in projectRows"
            :key="row.project.id"
            class="flex flex-wrap items-center gap-2 rounded-lg border border-leaf-100 px-3 py-2"
          >
            <span class="h-2.5 w-2.5 shrink-0 rounded-full" :style="{ backgroundColor: dotColor(row.draft.color) }"></span>
            <input
              v-model="row.draft.name"
              type="text"
              maxlength="50"
              class="w-48 rounded-lg border border-leaf-200 px-2.5 py-1.5 text-sm focus:border-leaf-400 focus:outline-none focus:ring-2 focus:ring-leaf-100"
            />
            <div class="flex items-center gap-1.5">
              <button
                type="button"
                class="rounded-full border px-2 py-0.5 text-[0.68rem]"
                :class="row.draft.color === null ? 'border-slate-600 text-slate-700' : 'border-leaf-200 text-gray-400'"
                @click="row.draft.color = null"
              >
                없음
              </button>
              <button
                v-for="c in PROJECT_COLORS"
                :key="c"
                type="button"
                class="h-4 w-4 rounded-full border-2 transition-transform"
                :class="row.draft.color === c ? 'scale-110 border-slate-600' : 'border-transparent'"
                :style="{ backgroundColor: c }"
                :title="c"
                @click="togglePaletteColor(row.draft, c)"
              ></button>
            </div>
            <div class="ml-auto flex items-center gap-1.5">
              <button
                class="rounded-lg bg-leaf-300 transition-colors hover:bg-leaf-400 font-medium px-3 py-1 text-xs text-leaf-900 disabled:cursor-not-allowed disabled:opacity-70"
                :disabled="projectEditSaving === row.project.id"
                @click="saveProject(row.project, row.draft)"
              >
                {{ projectEditSaving === row.project.id ? '저장 중...' : '저장' }}
              </button>
              <button class="rounded-lg bg-red-50 px-3 py-1 text-xs text-red-600" @click="removeProject(row.project)">
                삭제
              </button>
            </div>
          </li>
        </ul>
      </section>

      <!-- 툴바 -->
      <section class="mb-4 flex flex-wrap items-center gap-3">
        <div class="flex overflow-hidden rounded-lg border border-leaf-200 bg-white text-sm">
          <button
            class="px-3 py-1.5"
            :class="viewMode === 'list' ? 'bg-leaf-200 font-medium text-leaf-900' : 'text-gray-600 hover:bg-leaf-50'"
            @click="viewMode = 'list'"
          >
            ☰ 목록
          </button>
          <button
            class="border-l border-leaf-200 px-3 py-1.5"
            :class="viewMode === 'board' ? 'bg-leaf-200 font-medium text-leaf-900' : 'text-gray-600 hover:bg-leaf-50'"
            @click="viewMode = 'board'"
          >
            ▦ 포스트잇
          </button>
        </div>
        <select
          v-model="sortMode"
          class="rounded-lg border border-leaf-200 bg-white px-2.5 py-1.5 text-sm text-gray-700 focus:border-leaf-400 focus:outline-none"
          aria-label="정렬 기준"
          :title="sortMode === 'manual' ? '⠿ 손잡이를 끌어서 순서를 바꿀 수 있음' : '직접 정렬일 때만 끌어서 순서를 바꿀 수 있음'"
        >
          <option v-for="opt in SORT_OPTIONS" :key="opt.value" :value="opt.value">{{ opt.label }}</option>
        </select>
        <div class="flex gap-1.5">
          <button
            class="rounded-lg border px-3 py-1.5 text-sm"
            :class="filterStatus === '' ? 'border-leaf-300 bg-leaf-200 font-medium text-leaf-900' : 'border-leaf-200 bg-white text-gray-600 hover:bg-leaf-50'"
            @click="selectFilter('')"
          >
            전체
          </button>
          <button
            v-for="opt in STATUS_OPTIONS"
            :key="opt.value"
            class="rounded-lg border px-3 py-1.5 text-sm"
            :class="filterStatus === opt.value ? 'border-leaf-300 bg-leaf-200 font-medium text-leaf-900' : 'border-leaf-200 bg-white text-gray-600 hover:bg-leaf-50'"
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
            class="rounded-lg border border-leaf-200 px-2.5 py-1.5 text-sm focus:border-leaf-400 focus:outline-none focus:ring-2 focus:ring-leaf-100"
            @keyup.enter="loadAll"
          />
          <button
            class="rounded-lg border border-leaf-200 bg-white px-3 py-1.5 text-sm text-gray-600"
            @click="loadAll"
          >
            검색
          </button>
        </div>
        <button
          class="rounded-lg bg-leaf-300 px-3.5 py-1.5 text-sm font-semibold text-leaf-900 transition-colors hover:bg-leaf-400"
          @click="openCreate"
        >
          + 새 메모
        </button>
      </section>

      <p
        v-if="errorMessage"
        class="mb-3 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-600"
      >
        {{ errorMessage }}
      </p>

      <!-- 생성/수정 폼 -->
      <section v-if="showForm && editingId === null" class="mb-6 rounded-2xl border border-leaf-100 bg-white shadow-[0_1px_3px_rgba(85,120,50,0.06)] p-5">
        <h2 class="mb-4 text-lg text-slate-700">새 메모</h2>
        <!-- AI로 정리하기: 사용하지 않아 숨김 처리 (다시 쓰려면 아래 주석 해제 + 서버에 ANTHROPIC_API_KEY 설정)
        <div v-if="editingId === null" class="mb-4 rounded-xl border border-dashed border-leaf-300 bg-leaf-50 p-3">
          <label class="mb-1 block text-xs font-medium text-leaf-800">✨ AI로 정리하기</label>
          <textarea
            v-model="aiText"
            rows="3"
            maxlength="4000"
            placeholder="생각나는 대로 대충 적어주세요. 예) 금요일까지 주간보고 내야함 지표랑 이슈 정리 반쯤 했음"
            class="w-full rounded-lg border border-leaf-200 bg-white px-3 py-2 text-sm focus:border-leaf-400 focus:outline-none focus:ring-2 focus:ring-leaf-100"
          ></textarea>
          <div class="mt-2 flex items-center justify-between gap-2">
            <span class="text-[0.72rem] text-gray-500">정리 결과가 아래 칸에 채워지면 확인 후 저장하세요</span>
            <button
              type="button"
              class="rounded-lg bg-leaf-300 px-3.5 py-1.5 text-sm font-medium text-leaf-900 transition-colors hover:bg-leaf-400 disabled:cursor-not-allowed disabled:opacity-70"
              :disabled="aiLoading"
              @click="fillWithAi"
            >
              {{ aiLoading ? '정리 중...' : 'AI로 정리' }}
            </button>
          </div>
        </div>
        -->
        <MemoEditor :form="form" :projects="projects" :saving="saving" @save="submitForm" @cancel="closeForm" />
      </section>

      <!-- 목록 / 포스트잇 (⠿ 손잡이를 끌어 순서 이동) -->
      <p v-if="loading && memos.length === 0" class="py-8 text-center text-gray-400">불러오는 중...</p>
      <p v-else-if="!loading && memos.length === 0" class="py-8 text-center text-gray-400">
        메모 없음. 새 메모를 추가해주세요
      </p>
      <draggable
        :list="displayMemos"
        item-key="id"
        handle=".drag-handle"
        :disabled="sortMode !== 'manual'"
        :animation="180"
        ghost-class="opacity-40"
        :class="viewMode === 'board' ? 'flex flex-wrap items-start gap-5' : 'flex flex-col gap-3'"
        @end="onReorder"
      >
        <template #item="{ element: memo, index }">
          <article
            :class="
              viewMode === 'board'
                ? [
                    'relative flex max-w-full flex-col rounded-md px-4 pb-3 pt-2 shadow-[0_6px_14px_rgba(85,120,50,0.14)] hover:rotate-0',
                    memo.noteHeight ? '' : 'min-h-[210px]',
                    resizingId === memo.id ? 'rotate-0 select-none' : 'transition-transform',
                    editingId === memo.id ? 'rotate-0' : noteTilt(index)
                  ]
                : ['rounded-2xl border border-l-4 border-leaf-100 bg-white px-5 py-4 shadow-[0_1px_3px_rgba(85,120,50,0.06)]', cardBorderClass(memo.status)]
            "
            :style="viewMode === 'board' ? noteStyle(memo) : undefined"
          >
            <div class="mb-2 flex flex-wrap items-center gap-2.5">
              <button
                v-if="sortMode === 'manual'"
                type="button"
                class="drag-handle cursor-grab touch-none select-none text-lg leading-none text-gray-400 hover:text-leaf-700 active:cursor-grabbing"
                title="끌어서 순서 이동"
                aria-label="끌어서 순서 이동"
              >
                ⠿
              </button>
              <span class="rounded-[10px] px-2 py-0.5 text-[0.72rem] font-semibold" :class="badgeClass(memo.status)">
                {{ statusLabel(memo.status) }}
              </span>
              <span
                v-if="memo.projectId"
                class="inline-flex items-center gap-1.5 rounded-[10px] px-2 py-0.5 text-[0.72rem] font-semibold text-slate-600"
                :style="{ backgroundColor: viewMode === 'board' ? 'rgba(255,255,255,0.65)' : tintColor(memo.projectColor) }"
              >
                <span class="h-1.5 w-1.5 rounded-full" :style="{ backgroundColor: dotColor(memo.projectColor) }"></span>
                {{ memo.projectName }}
              </span>
              <span
                v-else
                class="rounded-[10px] border border-dashed border-leaf-200 px-2 py-0.5 text-[0.72rem] font-medium text-gray-400"
              >
                미분류
              </span>
              <h3
                v-if="viewMode === 'list'"
                class="text-[1.05rem]"
                :class="memo.status === 'DONE' ? 'text-gray-400 line-through' : 'text-slate-700'"
              >
                {{ memo.title }}
              </h3>
            </div>
            <!-- 수정: 해당 메모 카드 안에서 바로 수정 -->
            <MemoEditor
              v-if="editingId === memo.id"
              class="mt-1"
              :form="form"
              :projects="projects"
              :saving="saving"
              @save="submitForm"
              @cancel="closeForm"
            />
            <template v-else>
              <h3
                v-if="viewMode === 'board'"
                class="mb-1.5 break-words text-[1.05rem] font-semibold"
                :class="memo.status === 'DONE' ? 'text-gray-400 line-through' : 'text-slate-700'"
              >
                {{ memo.title }}
              </h3>
              <p
                v-if="memo.content"
                class="mb-3 whitespace-pre-wrap break-words text-sm text-gray-600"
                :class="contentClamp(memo)"
              >{{ memo.content }}</p>
              <p v-if="formatDateRange(memo)" class="mb-2 text-[0.78rem] text-gray-500">
                {{ formatDateRange(memo) }}
              </p>
              <div
                class="flex flex-wrap items-center justify-between gap-2"
                :class="viewMode === 'board' ? 'mt-auto flex-col !items-start border-t border-black/5 pt-2' : ''"
              >
                <span class="text-[0.78rem] text-gray-400" :title="'작성 ' + formatDate(memo.createdAt)">{{ formatDate(memo.updatedAt) }}</span>
                <div class="flex flex-wrap items-center gap-1">
                  <select
                    :value="memo.status"
                    class="rounded-lg border border-leaf-200 bg-white/80 px-2 py-1 text-xs"
                    @change="changeStatus(memo, ($event.target as HTMLSelectElement).value as MemoStatus)"
                  >
                    <option v-for="opt in STATUS_OPTIONS" :key="opt.value" :value="opt.value">
                      {{ opt.label }}
                    </option>
                  </select>
                  <button
                    class="rounded-lg px-2 py-1 text-xs"
                    :class="expandedId === memo.id ? 'bg-leaf-200 text-leaf-900' : 'bg-white/70 text-gray-600 hover:bg-leaf-100'"
                    @click="toggleProgress(memo)"
                  >
                    진행 기록
                  </button>
                  <button class="rounded-lg bg-white/70 px-2 py-1 text-xs text-gray-600 hover:bg-leaf-100" @click="openEdit(memo)">수정</button>
                  <button class="rounded-lg bg-red-50 px-2 py-1 text-xs text-red-600" @click="removeMemo(memo)">삭제</button>
                </div>
              </div>
            </template>

            <!-- 진행 기록 타임라인 -->
            <div v-if="expandedId === memo.id" class="mt-3 border-t border-black/5 pt-3">
              <div class="mb-3 flex gap-1.5">
                <input
                  v-model="progressText"
                  type="text"
                  placeholder="진행 상황을 기록해주세요 (예: 초안 작성 완료)"
                  maxlength="1000"
                  class="min-w-0 flex-1 rounded-lg border border-leaf-200 px-2.5 py-1.5 text-sm focus:border-leaf-400 focus:outline-none focus:ring-2 focus:ring-leaf-100"
                  @keyup.enter="submitProgress(memo)"
                />
                <button
                  class="rounded-lg bg-leaf-300 px-3 py-1.5 text-sm font-medium text-leaf-900 transition-colors hover:bg-leaf-400 disabled:cursor-not-allowed disabled:opacity-70"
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
                <li v-for="p in progressMap[memo.id]" :key="p.id" class="group flex gap-2.5">
                  <span class="mt-1.5 h-2 w-2 shrink-0 rounded-full bg-leaf-400"></span>
                  <div v-if="editingProgressId === p.id" class="flex min-w-0 flex-1 flex-col gap-1.5">
                    <textarea
                      v-model="editingProgressText"
                      rows="2"
                      maxlength="1000"
                      class="resize-y rounded-lg border border-leaf-200 bg-white px-2.5 py-1.5 text-sm focus:border-leaf-400 focus:outline-none focus:ring-2 focus:ring-leaf-100"
                    ></textarea>
                    <div class="flex justify-end gap-1">
                      <button type="button" class="rounded-lg bg-white/80 px-2 py-1 text-xs text-gray-600 hover:bg-leaf-100" @click="editingProgressId = null">취소</button>
                      <button type="button" class="rounded-lg bg-leaf-300 px-2.5 py-1 text-xs font-medium text-leaf-900 hover:bg-leaf-400" @click="saveProgress(memo, p)">저장</button>
                    </div>
                  </div>
                  <div v-else class="min-w-0 flex-1">
                    <p class="whitespace-pre-wrap break-words text-sm text-gray-700">{{ p.content }}</p>
                    <div class="flex items-center gap-2 text-[0.72rem] text-gray-400">
                      <span :title="p.updatedAt !== p.createdAt ? '수정 ' + formatDate(p.updatedAt) : undefined">
                        {{ formatDate(p.createdAt) }}{{ p.updatedAt !== p.createdAt ? ' (수정됨)' : '' }}
                      </span>
                      <button type="button" class="hover:text-leaf-700" @click="startEditProgress(p)">수정</button>
                      <button type="button" class="hover:text-red-600" @click="removeProgress(memo, p)">삭제</button>
                    </div>
                  </div>
                </li>
              </ul>
            </div>
            <!-- 오른쪽 아래 모서리를 끌어 포스트잇 크기 조절 -->
            <span
              v-if="viewMode === 'board' && !isNoteOpen(memo)"
              class="absolute bottom-0 right-0 flex h-5 w-5 cursor-se-resize touch-none items-end justify-end p-0.5 text-black/25 hover:text-leaf-800"
              title="끌어서 크기 조절"
              aria-label="끌어서 크기 조절"
              @pointerdown="startResize(memo, $event)"
            >
              <svg viewBox="0 0 10 10" class="h-3 w-3" fill="none" stroke="currentColor" stroke-width="1.3" aria-hidden="true">
                <path d="M9 3 3 9M9 6 6 9" />
              </svg>
            </span>
          </article>
        </template>
      </draggable>
    </main>
  </div>
</template>
