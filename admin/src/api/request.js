import axios from 'axios'
import { ElMessage } from 'element-plus'
import { getToken, removeToken } from '@/utils/token'
import router from '@/router'

const request = axios.create({
    baseURL: '/api', // 代理到后端
    timeout: 10000
})

// 请求拦截器：添加 token
request.interceptors.request.use(
    config => {
        const token = getToken()
        if (token) {
            config.headers['Authorization'] = `Bearer ${token}`
        }
        return config
    },
    error => Promise.reject(error)
)

// 响应拦截器：统一处理响应
request.interceptors.response.use(
    response => {
        const res = response.data
        if (res.code !== 200) {
            ElMessage.error(res.msg || '请求失败')
            if (res.code === 401) {
                removeToken()
                router.push('/login')
            }
            return Promise.reject(new Error(res.msg))
        }
        return res
    },
    error => {
        // 403/401 → Token 过期或无效，清除登录态并跳转
        if (error.response && (error.response.status === 403 || error.response.status === 401)) {
            ElMessage.warning('登录已过期，请重新登录')
            removeToken()
            router.push('/login')
            return Promise.reject(error)
        }
        ElMessage.error(error.message || '网络错误')
        return Promise.reject(error)
    }
)

export default request
