import { defineStore } from 'pinia'
import { getUserInfo } from '@/api/user.js'

export const useUserStore = defineStore('user', {
  state: () => ({
    user: null,
    token: '',
    menus: [],
    permissions: [],
  }),
  actions: {
    setUserInfo(data) {
      this.user = data.user // 直接存储完整用户对象
      this.token = data.token
      this.menus = data.menus
      this.permissions = data.permissions
    },
    // 新增：只更新用户信息（用于个人中心修改）
    updateUserInfo(userData) {
      if (this.user) {
        this.user = { ...this.user, ...userData }
      } else {
        this.user = userData
      }
    },
    async fetchUserInfo() {
      const res = await getUserInfo()
      if (res.code === 200) {
        const { user, menus, permissions } = res.data
        this.user = user // 直接存储完整用户对象
        this.menus = menus
        this.permissions = permissions
      } else {
        throw new Error(res.msg)
      }
    },
    clearUser() {
      this.user = null
      this.token = ''
      this.menus = []
      this.permissions = []
    },
  },
})
