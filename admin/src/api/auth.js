import request from './request'


export function login(data) {
  return request({
    url: '/auth/login',   // 后端登录接口路径
    method: 'post',
    data
  })
}


// 发送注册邮箱验证码
export function sendRegisterCode(data) {
  return request({
    url: '/auth/send-register-code',
    method: 'post',
    data
  })
}

// 注册
export function register(data) {
  return request({
    url: '/auth/register',
    method: 'post',
    data
  })
}
