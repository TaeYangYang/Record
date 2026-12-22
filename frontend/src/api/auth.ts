import api from './index'

interface AuthResponse {
  accessToken: string
  username: string
  role: string
}

interface ApiResponse<T> {
  success: boolean
  message?: string
  data?: T
}

export const authApi = {
  async login(username: string, password: string, rememberMe = true): Promise<AuthResponse> {
    const response = await api.post<ApiResponse<AuthResponse>>('/auth/login', { username, password, rememberMe })
    return response.data.data!
  },

  async signup(username: string, password: string, email?: string): Promise<AuthResponse> {
    const response = await api.post<ApiResponse<AuthResponse>>('/auth/signup', { username, password, email })
    return response.data.data!
  },

  async refresh(): Promise<AuthResponse> {
    const response = await api.post<ApiResponse<AuthResponse>>('/auth/refresh')
    return response.data.data!
  },

  async changePassword(currentPassword: string, newPassword: string): Promise<AuthResponse> {
    const response = await api.patch<ApiResponse<AuthResponse>>('/auth/password', { currentPassword, newPassword })
    return response.data.data!
  },

  async logout(): Promise<void> {
    await api.post('/auth/logout')
  },

  async me(): Promise<{ id: number; username: string; role: string }> {
    const response = await api.get<ApiResponse<{ id: number; username: string; role: string }>>('/auth/me')
    return response.data.data!
  }
}
