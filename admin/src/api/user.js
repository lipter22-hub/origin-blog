import request from './request'

// 分页查询
export function getUserPage(params) {
  return request({
    url: '/user/page',
    method: 'get',
    params
  })
}

// 新增用户
export function addUser(data) {
  return request({
    url: '/user/add',
    method: 'post',
    data
  })
}

// 更新用户
export function updateUser(data) {
  return request({
    url: '/user/update',
    method: 'put',
    data
  })
}

// 删除用户
export function deleteUser(id) {
  return request({
    url: `/user/${id}`,
    method: 'delete'
  })
}

// 获取当前用户信息（用于刷新页面时恢复用户状态）
export function getUserInfo() {
  return request({
    url: '/user/info',   // 请根据您的后端实际路径修改
    method: 'get'
  })
}

// 个人中心/修改密码
export function updatePassword(data) {
  return request({
    url: '/user/password',  // 对应后端 @PutMapping("/password")
    method: 'put',
    data
  })
}

//个人中心/ 更新用户个人信息（使用独立接口）
export function updateUserInfo(data) {
  return request({
    url: '/user/profile',   // 对应后端 @PutMapping("/profile")
    method: 'put',
    data
  })
}

// 发送邮箱验证码
export function sendEmailCode(data) {
  return request({
    url: '/user/send-code',
    method: 'post',
    data
  })
}

// 通过邮箱验证码修改密码
export function updatePasswordWithCode(data) {
  return request({
    url: '/user/update-password',
    method: 'post',
    data
  })
}
