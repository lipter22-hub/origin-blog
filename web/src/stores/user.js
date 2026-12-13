import { defineStore } from 'pinia'
import { setToken, removeToken, getToken, getUser, setUser, removeUser } from '@/utils/token'

/** 解析 JWT payload（不验证签名，仅读取 exp 等字段） */
function parseJwt(token) {
  try {
    const payload = token.split('.')[1]
    return JSON.parse(atob(payload))
  } catch { return null }
}

/** 检查 token 是否过期 */
function isTokenExpired(token) {
  if (!token) return true
  const jwt = parseJwt(token)
  if (!jwt || !jwt.exp) return false // 无法解析时不判定过期
  return Date.now() >= jwt.exp * 1000
}

// 用户状态管理（Pinia），管理登录态和用户信息
export const useUserStore = defineStore('user', {
  state: () => {
    const token = getToken() || ''
    // 初始化时检查 token 是否过期，过期则自动清除
    if (token && isTokenExpired(token)) {
      removeToken()
      removeUser()
      return { user: null, token: '' }
    }
    return { user: getUser(), token, unreadCount: 0 }
  },
  getters: {
    // 是否已登录（token 存在 + 未过期）
    isLoggedIn: (state) => !!state.token && !isTokenExpired(state.token),
    // 用户昵称（昵称 > username）
    displayName: (state) => state.user?.nickname || state.user?.username || '',
  },
  actions: {
    // 登录成功后保存用户信息 + Token（双写内存 + localStorage）
    setLoginData(userData, token) {
      this.user = userData
      this.token = token
      setToken(token)
      setUser(userData)
    },
    // 设置未读通知数
    setUnreadCount(n) { this.unreadCount = n },
    // 减少一条未读数（标记单条已读时调用）
    decUnreadCount() { if (this.unreadCount > 0) this.unreadCount-- },

    // 退出登录，清除所有状态
    logout() {
      this.user = null
      this.token = ''
      this.unreadCount = 0
      removeToken()
      removeUser()
    },
  },
})