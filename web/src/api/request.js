import axios from 'axios'
import { ElMessage } from 'element-plus'
import { getToken, removeToken, removeUser } from '@/utils/token'

// 创建 axios 实例，复用管理端模式
const request = axios.create({
  baseURL: '/api',
  timeout: 35000,  // 35s，留足余量给 AI Function Calling（最多两次 API 调用，每次 30s）
})

// 请求拦截器：自动附带 JWT Token（用户已登录时）
request.interceptors.request.use(
  (config) => {
    const token = getToken()
    if (token) {
      config.headers['Authorization'] = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error),
)

// 响应拦截器：统一处理错误提示
request.interceptors.response.use(
  (response) => {
    const res = response.data
    // 后端统一返回 Result 对象，code !== 200 表示业务异常
    if (res.code !== 200) {
      ElMessage.error(res.msg || '请求失败')
      // 401 表示 Token 过期或无效，清除登录状态
      if (res.code === 401) {
        removeToken()
        removeUser()
        window.location.href = '/login'
      }
      return Promise.reject(new Error(res.msg))
    }
    return res
  },
  (error) => {
    // 403/401 → Token 过期或无效，清除登录态并跳转
    if (error.response && (error.response.status === 403 || error.response.status === 401)) {
      ElMessage.warning('登录已过期，请重新登录')
      removeToken()
      removeUser()
      window.location.href = '/login'
      return Promise.reject(error)
    }
    ElMessage.error(error.message || '网络错误')
    return Promise.reject(error)
  },
)

export default request