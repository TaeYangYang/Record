import api from './index'

export type MemoStatus = 'TODO' | 'IN_PROGRESS' | 'DONE'

// 프로젝트 필터: 프로젝트 id 또는 'unassigned'(미분류)
export type MemoProjectFilter = number | 'unassigned'

export interface Memo {
  id: number
  title: string
  content: string | null
  status: MemoStatus
  statusLabel: string
  startDate: string | null
  endDate: string | null
  projectId: number | null
  projectName: string | null
  projectColor: string | null
  sortOrder: number | null
  noteWidth: number | null
  noteHeight: number | null
  createdAt: string
  updatedAt: string
}

export interface MemoSummary {
  total: number
  todo: number
  inProgress: number
  done: number
}

export interface MemoProgress {
  id: number
  content: string
  createdAt: string
  updatedAt: string
}

export interface MemoPayload {
  title: string
  content: string
  status: MemoStatus
  startDate: string | null
  endDate: string | null
  projectId: number | null
}

interface ApiResponse<T> {
  success: boolean
  message?: string
  data?: T
}

export const memoApi = {
  async list(
    status?: MemoStatus | '',
    keyword?: string,
    project?: MemoProjectFilter
  ): Promise<Memo[]> {
    const params: Record<string, string> = {}
    if (status) params.status = status
    if (keyword) params.keyword = keyword
    if (typeof project === 'number') params.projectId = String(project)
    else if (project === 'unassigned') params.unassigned = 'true'
    const res = await api.get<ApiResponse<Memo[]>>('/memos', { params })
    return res.data.data!
  },

  async summary(): Promise<MemoSummary> {
    const res = await api.get<ApiResponse<MemoSummary>>('/memos/summary')
    return res.data.data!
  },

  async create(payload: MemoPayload): Promise<Memo> {
    const res = await api.post<ApiResponse<Memo>>('/memos', payload)
    return res.data.data!
  },

  async update(id: number, payload: MemoPayload): Promise<Memo> {
    const res = await api.put<ApiResponse<Memo>>(`/memos/${id}`, payload)
    return res.data.data!
  },

  async changeStatus(id: number, status: MemoStatus): Promise<Memo> {
    const res = await api.patch<ApiResponse<Memo>>(`/memos/${id}/status`, { status })
    return res.data.data!
  },

  // 대충 적은 내용을 AI가 정리한 메모 초안 (저장되지 않음)
  async aiDraft(text: string): Promise<MemoPayload> {
    const res = await api.post<ApiResponse<MemoPayload & { content: string }>>('/memos/ai-draft', { text }, { timeout: 90000 })
    return res.data.data!
  },

  async changeSize(id: number, width: number, height: number): Promise<Memo> {
    const response = await api.patch<ApiResponse<Memo>>(`/memos/${id}/size`, { width, height })
    return response.data.data
  },

  async updateProgress(memoId: number, progressId: number, content: string): Promise<MemoProgress> {
    const response = await api.put<ApiResponse<MemoProgress>>(`/memos/${memoId}/progresses/${progressId}`, { content })
    return response.data.data
  },

  async removeProgress(memoId: number, progressId: number): Promise<void> {
    await api.delete(`/memos/${memoId}/progresses/${progressId}`)
  },

  async reorder(memoIds: number[]): Promise<void> {
    await api.put('/memos/order', { memoIds })
  },

  async remove(id: number): Promise<void> {
    await api.delete(`/memos/${id}`)
  },

  async listProgress(memoId: number): Promise<MemoProgress[]> {
    const res = await api.get<ApiResponse<MemoProgress[]>>(`/memos/${memoId}/progresses`)
    return res.data.data!
  },

  async addProgress(memoId: number, content: string): Promise<MemoProgress> {
    const res = await api.post<ApiResponse<MemoProgress>>(`/memos/${memoId}/progresses`, { content })
    return res.data.data!
  }
}
