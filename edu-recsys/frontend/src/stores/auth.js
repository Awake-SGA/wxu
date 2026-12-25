import { defineStore } from 'pinia'
import { authApi } from '../api'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    user: JSON.parse(localStorage.getItem('user') || 'null')
  }),
  getters: {
    isLogin: (state) => !!state.token,
    isAdmin: (state) => state.user?.role === 'ADMIN'
  },
  actions: {
    setAuth(resp) {
      this.token = resp.token
      this.user = {
        studentId: resp.studentId,
        username: resp.username,
        realName: resp.realName,
        role: resp.role,
        major: resp.major,
        grade: resp.grade ?? null
      }
      localStorage.setItem('token', resp.token)
      localStorage.setItem('user', JSON.stringify(this.user))
    },
    async login(form) {
      const res = await authApi.login(form)
      this.setAuth(res.data)
      return res.data
    },
    async register(form) {
      const res = await authApi.register(form)
      return res.data
    },
    logout() {
      this.token = ''
      this.user = null
      localStorage.removeItem('token')
      localStorage.removeItem('user')
    }
  }
})
