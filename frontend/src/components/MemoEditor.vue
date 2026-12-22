<script setup lang="ts">
import type { MemoStatus } from '@/api/memo'
import type { Project } from '@/api/project'

// 새 메모 작성과 메모 카드 안 바로 수정에서 함께 쓰는 입력 폼
defineProps<{
  form: {
    title: string
    content: string
    status: MemoStatus
    startDate: string
    endDate: string
    projectId: number | null
  }
  projects: Project[]
  saving: boolean
}>()

const emit = defineEmits<{ (e: 'save'): void; (e: 'cancel'): void }>()

const STATUS_OPTIONS: { value: MemoStatus; label: string }[] = [
  { value: 'TODO', label: '할 일' },
  { value: 'IN_PROGRESS', label: '진행 중' },
  { value: 'DONE', label: '완료' }
]
</script>

<template>
  <div>
    <div class="mb-3.5 flex flex-col gap-1">
      <label class="text-xs font-medium text-gray-600">제목</label>
      <input
        v-model="form.title"
        type="text"
        placeholder="제목"
        maxlength="200"
        class="w-full min-w-0 rounded-lg border border-leaf-200 bg-white px-3 py-2.5 text-[0.95rem] focus:border-leaf-400 focus:outline-none focus:ring-2 focus:ring-leaf-100"
      />
    </div>
    <div class="mb-3.5 flex flex-col gap-1">
      <label class="text-xs font-medium text-gray-600">내용</label>
      <textarea
        v-model="form.content"
        rows="5"
        placeholder="내용을 입력해주세요"
        class="w-full min-w-0 resize-y rounded-lg border border-leaf-200 bg-white px-3 py-2.5 text-[0.95rem] focus:border-leaf-400 focus:outline-none focus:ring-2 focus:ring-leaf-100"
      ></textarea>
    </div>
    <div class="mb-3.5 flex flex-wrap gap-3">
      <div class="flex min-w-[160px] flex-1 flex-col gap-1">
        <label class="text-xs font-medium text-gray-600">진행상태</label>
        <select
          v-model="form.status"
          class="w-full min-w-0 rounded-lg border border-leaf-200 bg-white px-3 py-2.5 text-[0.95rem] focus:border-leaf-400 focus:outline-none focus:ring-2 focus:ring-leaf-100"
        >
          <option v-for="opt in STATUS_OPTIONS" :key="opt.value" :value="opt.value">
            {{ opt.label }}
          </option>
        </select>
      </div>
      <div class="flex min-w-[160px] flex-1 flex-col gap-1">
        <label class="text-xs font-medium text-gray-600">프로젝트</label>
        <select
          v-model="form.projectId"
          class="w-full min-w-0 rounded-lg border border-leaf-200 bg-white px-3 py-2.5 text-[0.95rem] focus:border-leaf-400 focus:outline-none focus:ring-2 focus:ring-leaf-100"
        >
          <option :value="null">미분류</option>
          <option v-for="p in projects" :key="p.id" :value="p.id">{{ p.name }}</option>
        </select>
      </div>
    </div>
    <div class="mb-3.5 flex flex-wrap gap-3">
      <div class="flex min-w-[140px] flex-1 flex-col gap-1">
        <label class="text-xs font-medium text-gray-600">시작일 (선택)</label>
        <input
          v-model="form.startDate"
          type="date"
          class="w-full min-w-0 rounded-lg border border-leaf-200 bg-white px-3 py-2.5 text-[0.95rem] focus:border-leaf-400 focus:outline-none focus:ring-2 focus:ring-leaf-100"
        />
      </div>
      <div class="flex min-w-[140px] flex-1 flex-col gap-1">
        <label class="text-xs font-medium text-gray-600">종료일 (선택)</label>
        <input
          v-model="form.endDate"
          type="date"
          :min="form.startDate || undefined"
          class="w-full min-w-0 rounded-lg border border-leaf-200 bg-white px-3 py-2.5 text-[0.95rem] focus:border-leaf-400 focus:outline-none focus:ring-2 focus:ring-leaf-100"
        />
      </div>
    </div>
    <div class="flex justify-end gap-2">
      <button type="button" class="rounded-lg bg-white/80 px-4 py-2 text-gray-600 hover:bg-leaf-100" @click="emit('cancel')">취소</button>
      <button
        class="rounded-lg bg-leaf-300 transition-colors hover:bg-leaf-400 font-medium px-5 py-2 text-leaf-900 disabled:cursor-not-allowed disabled:opacity-70"
        :disabled="saving"
        @click="emit('save')"
      >
        {{ saving ? '저장 중...' : '저장' }}
      </button>
    </div>
  </div>
</template>
