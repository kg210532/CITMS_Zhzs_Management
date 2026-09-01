import request from '@/utils/request'
import { API_BASE } from '@/config/constants'

// 验证码图片地址（直接由 <img> 加载，经 Vite 代理，会话 Cookie 随之建立）
export function captchaImageUrl() {
  return `${API_BASE}/captcha/captchaImage?type=math&_t=${Date.now()}`
}

// 登录：RuoYi Shiro 会话认证（无 JWT）
export function login(data) {
  return request({
    url: '/login',
    method: 'post',
    data: {
      username: data.username,
      password: data.password,
      validateCode: data.validateCode,
      rememberMe: data.rememberMe || false
    }
  })
}

// 退出（RuoYi LogoutFilter）
export function logout() {
  return request({ url: '/logout', method: 'get' })
}
