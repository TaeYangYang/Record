import api from './index'

interface LoginResponse {
  token: string
  username: string
  role: string
}

interface ApiResponse<T> {
  success: boolean
  message?: string
  data?: T
}

export const authApi = {
  async login(username: string, password: string): Promise<LoginResponse> {
    const response = await api.post<ApiResponse<LoginResponse>>('/auth/login', { username, password })
    return response.data.data!
  },

  async me(): Promise<{ id: number; username: string; role: string }> {
    const response = await api.get<ApiResponse<{ id: number; username: string; role: string }>>('/auth/me')
    return response.data.data!
  },

  async signup(username: string, password: string, email?: string): Promise<{ id: number; username: string }> {
    const response = await api.post<ApiResponse<{ id: number; username: string }>>('/auth/signup', {
      username,
      password,
      email
    })
    return response.data.data!
  }
}
