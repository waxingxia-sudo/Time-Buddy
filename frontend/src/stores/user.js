import { defineStore } from 'pinia'
import { api } from '@/api'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    user: null,
  }),
  getters: {
    isLoggedIn: (state) => !!state.token,
    displayName: (state) => state.user?.nickname || state.user?.username || '用户',
  },
  actions: {
    async login(username, password) {
      const res = await api.login({ username, password })
      this.token = res.data.token
      this.user = res.data.user
      localStorage.setItem('token', this.token)
    },
    async register(data) {
      const res = await api.register(data)
      this.token = res.data.token
      this.user = res.data.user
      localStorage.setItem('token', this.token)
    },
    async fetchProfile() {
      if (!this.token) return
      try {
        const res = await api.profile()
        this.user = res.data
      } catch (e) {
        /* 401 已由 request.js 统一处理 */
      }
    },
    logout() {
      this.token = ''
      this.user = null
      localStorage.removeItem('token')
      api.logout().catch(() => {})
    },
  },
})
