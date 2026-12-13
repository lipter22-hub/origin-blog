// Token 存储 Key，与管理端 cms-frontend 保持一致
const TOKEN_KEY = 'cms_token'
const USER_KEY = 'cms_user'

// 从 localStorage 获取 JWT Token
export function getToken() {
  return localStorage.getItem(TOKEN_KEY)
}

// 存储 JWT Token 到 localStorage
export function setToken(token) {
  localStorage.setItem(TOKEN_KEY, token)
}

// 删除 Token（退出登录时调用）
export function removeToken() {
  localStorage.removeItem(TOKEN_KEY)
}

// 从 localStorage 获取用户信息（页面刷新恢复用）
export function getUser() {
  try {
    const raw = localStorage.getItem(USER_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

// 存储用户信息到 localStorage
export function setUser(user) {
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}

// 删除用户信息
export function removeUser() {
  localStorage.removeItem(USER_KEY)
}