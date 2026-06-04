import { defineStore } from 'pinia'
import Cookies from 'js-cookie'
import { login as loginApi, getUserInfo } from '@/api/auth'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: Cookies.get('token') || '',
    userInfo: null,
    userInfoLoaded: false,
  }),

  getters: {
    isLoggedIn: (state) => !!state.token,
    role: (state) => state.userInfo?.role || '',
    userId: (state) => state.userInfo?.id || null,
    username: (state) => state.userInfo?.username || '',
    realName: (state) => state.userInfo?.realName || '',
  },

  actions: {
    // 登录
    async login(loginData) {
      try {
        const res = await loginApi(loginData)
        const { token, user } = res.data
        this.token = token
        this.userInfo = user
        // Token 存储在 Cookie 中（设置 HttpOnly 需要服务端配合，前端设置 secure/sameSite）
        Cookies.set('token', token, {
          expires: 7,
          secure: window.location.protocol === 'https:',
          sameSite: 'strict',
        })
        return res
      } catch (error) {
        throw error
      }
    },

    // 获取用户信息（从后端 API 获取，不依赖 Cookie）
    async fetchUserInfo() {
      try {
        const res = await getUserInfo()
        this.userInfo = res.data
        this.userInfoLoaded = true
        return res
      } catch (error) {
        throw error
      }
    },

    // 从 token 初始化用户信息（替代从 Cookie 读取 userInfo）
    async initUserFromToken() {
      if (this.token && !this.userInfoLoaded) {
        try {
          await this.fetchUserInfo()
        } catch {
          // Token 可能过期，清除状态
          this.logout()
        }
      }
    },

    // 退出登录
    logout() {
      this.token = ''
      this.userInfo = null
      this.userInfoLoaded = false
      Cookies.remove('token')
    },
  },
})
