import api from './index'

export interface Project {
  id: number
  name: string
  color: string | null
  createdAt: string
  updatedAt: string
}

export interface ProjectPayload {
  name: string
  color: string | null
}

interface ApiResponse<T> {
  success: boolean
  message?: string
  data?: T
}

export const projectApi = {
  async list(): Promise<Project[]> {
    const res = await api.get<ApiResponse<Project[]>>('/projects')
    return res.data.data!
  },

  async create(payload: ProjectPayload): Promise<Project> {
    const res = await api.post<ApiResponse<Project>>('/projects', payload)
    return res.data.data!
  },

  async update(id: number, payload: ProjectPayload): Promise<Project> {
    const res = await api.patch<ApiResponse<Project>>(`/projects/${id}`, payload)
    return res.data.data!
  },

  async remove(id: number): Promise<void> {
    await api.delete(`/projects/${id}`)
  }
}
