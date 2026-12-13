import request from './request'

export function getDeptList() {
  return request({
    url: '/dept/list',
    method: 'get'
  })
}
