import axios from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'
import { API_BASE } from '@/config/constants'
import { clearAuth } from '@/utils/auth'

// Shiro 会话 Cookie 认证：不依赖 JWT，由浏览器自动携带 JSESSIONID。
const request = axios.create({
  baseURL: API_BASE,
  timeout: 15000,
  withCredentials: true, // 关键：携带 JSESSIONID，经 Vite 代理透传
  headers: { 'Content-Type': 'application/x-www-form-urlencoded' }
})

// 请求拦截：表单提交（RuoYi 后端接口多为表单参数）
request.interceptors.request.use(
  (config) => {
    const data = config.data
    if (data instanceof FormData) {
      // 文件上传：交给 axios 自动设置 multipart/form-data 边界
      if (config.headers) delete config.headers['Content-Type']
    } else if (config.method && config.method.toLowerCase() === 'post' && data && typeof data === 'object' && !(data instanceof URLSearchParams)) {
      // 转表单格式（与 RuoYi 后端 @RequestParam 匹配）
      const params = new URLSearchParams()
      Object.keys(data).forEach((k) => {
        if (data[k] !== undefined && data[k] !== null) params.append(k, data[k])
      })
      config.data = params
    }
    return config
  },
  (error) => Promise.reject(error)
)

// 响应拦截
request.interceptors.response.use(
  (response) => {
    // 文件下载（blob/arraybuffer）：原样返回，由调用方处理二进制流
    if (response.config.responseType === 'blob' || response.config.responseType === 'arraybuffer') {
      return response
    }
    const data = response.data
    // 会话失效：后端 Shiro 对未登录请求返回登录页 HTML（302 被 axios 跟随）
    if (typeof data === 'string') {
      clearAuth()
      window.location.href = '/login'
      return Promise.reject(new Error('会话已失效，请重新登录'))
    }
    if (data && data.code === 0) {
      return data
    }
    // 业务错误
    const msg = (data && data.msg) || '请求失败'
    ElMessage.error(msg)
    return Promise.reject(new Error(msg))
  },
  (error) => {
    let msg = '网络异常，请稍后重试'
    if (error.response) {
      if (error.response.status === 401 || error.response.status === 403) {
        msg = '登录已过期或未授权'
        clearAuth()
        window.location.href = '/login'
      } else {
        msg = `服务错误(${error.response.status})`
      }
    }
    ElMessage.error(msg)
    return Promise.reject(error)
  }
)

export default request
