import api from './index'

export type UserRole = 'USER' | 'ADMIN'

export interface AdminUser {
  id: number
  username: string
  email: string | null
  role: UserRole
  createdAt: string
}

interface ApiResponse<T> {
  success: boolean
  message?: string
  data?: T
}

export const adminApi = {
  async getUsers(): Promise<AdminUser[]> {
    const response = await api.get<ApiResponse<AdminUser[]>>('/admin/users')
    return response.data.data!
  },

  async changeRole(id: number, role: UserRole): Promise<AdminUser> {
    const response = await api.patch<ApiResponse<AdminUser>>(`/admin/users/${id}/role`, { role })
    return response.data.data!
  }
}
