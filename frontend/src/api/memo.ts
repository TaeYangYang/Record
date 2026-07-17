import api from './index'

export type MemoStatus = 'TODO' | 'IN_PROGRESS' | 'DONE'

export interface Memo {
  id: number
  title: string
  content: string | null
  status: MemoStatus
  statusLabel: string
  startDate: string | null
  endDate: string | null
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
}

export interface MemoPayload {
  title: string
  content: string
  status: MemoStatus
  startDate: string | null
  endDate: string | null
}

interface ApiResponse<T> {
  success: boolean
  message?: string
  data?: T
}

export const memoApi = {
  async list(status?: MemoStatus | '', keyword?: string): Promise<Memo[]> {
    const params: Record<string, string> = {}
    if (status) params.status = status
    if (keyword) params.keyword = keyword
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
